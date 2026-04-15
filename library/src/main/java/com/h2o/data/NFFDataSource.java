package com.h2o.data;

import org.apache.commons.lang3.StringUtils;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;

/*
 Steps to decode datatable NFF format:
 1) Read the .meta_nff file
    a) First row is just a marker - ignore this
    b) Second row has the number of rows in the data
    c) Third row has the headers - filename,stype,meta,colname
    d) Each consecutive row now represents the nff files corresponding to each column
 2) Read the row meta data for each column (stored in a separate file)
 3) To generate one row in the orignal data - will need one value from each of the column file
    This would entail having n=number of column open file pointers at any given point.
    String columns are represented by two files ( need to be read with the seek of the offset)
 4) The open file pointers would be used to read one field from each of the n files and populate one row at a time
    Loop through all the rows in each of the n files to generated back all the rows.
    Keep flushing the rows read to disk at regular intervals  ( might need optimizations)
 */

public class NFFDataSource extends DataSource {

    private String inputNffDirectory;
    private int numRows, numColumns;
    private BufferedReader metaNffReader;
    private TreeMap<String, List<String>> metaNff;
    private String fieldSeparator;
    private boolean[] isCategorical;
    // TODO - currently opens the n files simultaneously- each having data of a column
    private TreeMap<String, ArrayList<BufferedInputStream>> filePointers;
    private HashMap<String, Integer> s4CountMap;
    private HashMap<String, Integer> s8CountMap;
    private HashMap<String, Long> previousOffsetS4Map;
    private HashMap<String, Long> previousOffsetS8Map;
    private double[] minima, maxima;
    private String[] fileHeader;

    public NFFDataSource(String uri) {
        this.inputNffDirectory = uri + "/";
        this.fieldSeparator = ",";
        this.filePointers = new TreeMap<>();
        this.s4CountMap = new HashMap<>();
        this.s8CountMap = new HashMap<>();
        this.previousOffsetS4Map = new HashMap<>();
        this.previousOffsetS8Map = new HashMap<>();
        subsetColumns = new ArrayList();
        try {
            initialize();
        } catch (Exception e) {
            e.printStackTrace();
        }

    }

    public String[] getFileHeader() {
        return fileHeader;
    }

    public void setFileHeader(String[] nffHeader) {
        fileHeader = fileHeader;
    }

    public int getNumRows() {
        return numRows;
    }

    public int getNumCols() {
        return numColumns;
    }

    public boolean[] isCategorical() {
        return isCategorical;
    }

    public String[] getColNames() {
        return colNames;
    }

    public String[] getRowNames() {
        return this.getRowNames();
    }

    public List getNextRow() {
        return getNext();
    }

    public double[] getDataLimits(int col) {
        return new double[]{minima[col], maxima[col]};
    }

    public int getNumValues(int col) {
        return 0;
    }

    public int getColIndex(String colName) {
        for (int j = 0; j < colNames.length; j++) {
            if (colNames[j].equals(colName))
                return j;
        }
        return -1;
    }

    public Table getAggregatedTable(int[] variableIndices) {
        Aggregator aggregator = new Aggregator(this);
        Table aggregatedTable = aggregator.compute(variableIndices, false);
        return aggregatedTable;
    }


    public String getUri(){
        return this.inputNffDirectory;
    }

    public void initialize() throws IOException {
        try {
            this.metaNffReader = new BufferedReader(new FileReader(inputNffDirectory + "_meta.nff"));
            this.metaNff = new TreeMap<>();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }
        String[] row;
        String line = this.metaNffReader.readLine(); // first row
        String numRows = line = this.metaNffReader.readLine(); // second row
        String header = line = this.metaNffReader.readLine(); // file header
        this.fileHeader = header.split(",");

        line = this.metaNffReader.readLine(); // fourth row onwards
        while (line != null) {
            row = StringUtils.splitByWholeSeparatorPreserveAllTokens(line,",");
            for (int j = 0; j < row.length; j++)
                row[j] = row[j].replaceAll("^\"|\"$", "");
            this.metaNff.put(row[0], new ArrayList<>(Arrays.asList(row)).subList(1, row.length));
            line = this.metaNffReader.readLine();
        }
        this.numColumns = this.metaNff.keySet().size();
        int bufferSize = 16384; // TODO - fix
        this.metaNff.forEach((k, v) -> {
            try {
                ArrayList<BufferedInputStream> a = new ArrayList<>();
                if(v.get(0).compareToIgnoreCase("s4")==0 || v.get(0).compareToIgnoreCase("s8")==0){
                    a.add(new BufferedInputStream(new FileInputStream(this.inputNffDirectory + k), bufferSize));
                    a.add(new BufferedInputStream(new FileInputStream(this.inputNffDirectory + k + "_str"), bufferSize));
                    this.filePointers.put(k, a);
                }else {
                    a.add(new BufferedInputStream(new FileInputStream(this.inputNffDirectory + k), bufferSize));
                    this.filePointers.put(k, a);
                }
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
        });

//        this.outputRow = new ArrayList<>();//new StringBuilder();
        //TODO - take care of big-endian < - > little-endian conversions as bytes need to be read and decoded properly
        // Can use something like - (ByteOrder.nativeOrder().equals(ByteOrder.BIG_ENDIAN)
        numRowsRead = 0;
        this.numRows = Integer.parseInt(numRows.split("=")[1].trim());
        getColumnNames();
        getColumnTypes();
        getLimits();
    }

    private static String trimQuotes(String s) {
        if (s.startsWith("\""))
            s = s.substring(1, s.length());
        if (s.endsWith("\""))
            s = s.substring(0, s.length() - 1);
        return s;
    }

    private List getNext() {
        // count of number of string read
        int s4Count, s8Count;
        ArrayList<String> outputRow = new ArrayList<>();
        for (String key : this.filePointers.keySet()) {
            BufferedInputStream inputStream = this.filePointers.get(key).get(0);
            BufferedInputStream s4inputStream = null;
            long previousOffsetS4, previousOffsetS8;
            if(this.filePointers.get(key).size() == 2){
                s4inputStream = this.filePointers.get(key).get(1);
            }
            try {
                // Skip columns if the user wants only a subset of columns
                if (!this.subsetColumns.isEmpty() && !this.subsetColumns.contains(this.metaNff.get(key).get(2)))
                    continue;

                // Read the byte stream of the line
                String colType = this.metaNff.get(key).get(0);
                // C types - http://en.cppreference.com/w/cpp/types/integer
                switch (colType) {
                    case "i1":
                        byte[] bytes = new byte[1];
                        inputStream.read(bytes);
                        outputRow.add(Integer.toString(getI(bytes))); // read 1 byte
                        break;
                    case "i2": // todo - check if it can be implemented using ByteBuffer
                        bytes = new byte[2];
                        inputStream.read(bytes);
                        outputRow.add(Integer.toString(getI(bytes)));
                        break;
                    case "i4":
                        bytes = new byte[4];
                        inputStream.read(bytes);
                        String i4Value = Integer.toString(getI(bytes));
                        if(i4Value.compareTo(String.valueOf(Integer.MIN_VALUE))==0){
                            outputRow.add("");
                        }else {
                            outputRow.add(i4Value);
                        }
                        break;
                    case "i8":
                        bytes = new byte[8];
                        inputStream.read(bytes);
                        outputRow.add(Long.toString(getI8(bytes)));
                        break;
                    case "b1":
                        int value = inputStream.read();
                        //                            if (ss == 1) outputRow.add(true);
                        //                            else if (ss == 0) outputRow.add(false);
                        //                            else outputRow.add("null");
                        outputRow.add(Integer.toString(value));
                        break;
                    case "r4": // todo - can't generate test data from datatable - not sure if implemented
                        bytes = new byte[4];
                        inputStream.read(bytes);
                        float valueR4 = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getFloat();
                        outputRow.add(Float.toString(valueR4));
                        break;
                    case "r8":
                        bytes = new byte[8];
                        inputStream.read(bytes);
                        double valueR8 = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getDouble();
                        outputRow.add(Double.toString(valueR8));
                        break;
                    case "d2": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[2];
                        inputStream.read(bytes);
                        break;
                    case "d4": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[4];
                        inputStream.read(bytes);
                        break;
                    case "d8": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[8];
                        inputStream.read(bytes);
                        break;
                    case "s4":
                        if(!this.previousOffsetS4Map.containsKey(key)){
                            previousOffsetS4 = -1L;
                            this.previousOffsetS4Map.put(key,previousOffsetS4);
                        }else{
                            previousOffsetS4 = this.previousOffsetS4Map.get(key);
                        }

                        if (!this.s4CountMap.containsKey(key)) {
                            s4Count = 0;
                            this.s4CountMap.put(key, 0);
                        } else {
                            s4Count = this.s4CountMap.get(key);
                        }
                        DataOffsetS4 dataOffsetS4 = readS4(inputStream, s4inputStream, 4, previousOffsetS4, s4Count);
                        s4Count++;
                        this.s4CountMap.put(key,s4Count);
                        previousOffsetS4Map.put(key,dataOffsetS4.getS4PreviousOffset());
                        // update the offset of bytes read for this column in the map
                        outputRow.add(dataOffsetS4.getData());
                        break;
                    case "s8": // todo - not sure if implemented in datatable - but the below should work
                        if(!this.previousOffsetS8Map.containsKey(key)){
                            previousOffsetS8 = -1L;
                            this.previousOffsetS8Map.put(key,previousOffsetS8);
                        }else{
                            previousOffsetS8 = this.previousOffsetS8Map.get(key);
                        }

                        if (!this.s8CountMap.containsKey(key)) {
                            s8Count = 0;
                            this.s8CountMap.put(key, 0);
                        } else {
                            s8Count = this.s8CountMap.get(key);
                        }
                        DataOffsetS4 dataOffsetS8 = readS4(inputStream, s4inputStream, 8, previousOffsetS8, s8Count);
                        s8Count++;
                        this.s8CountMap.put(key, s8Count);
                        previousOffsetS8Map.put(key,dataOffsetS8.getS4PreviousOffset());
                        // update the offset of bytes read for this column in the map
                        outputRow.add(dataOffsetS8.getData());
                        break;
                    case "sx": // todo - implement this
                        break;
                    case "e1": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[1];
                        inputStream.read(bytes);
                        break;
                    case "e2": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[2];
                        inputStream.read(bytes);
                        break;
                    case "e4": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[4];
                        inputStream.read(bytes);
                        break;
                    case "t8": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[8];
                        inputStream.read(bytes);
                        break;
                    case "T4": //todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[4];
                        inputStream.read(bytes);
                        break;
                    case "t4": //todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[4];
                        inputStream.read(bytes);
                        break;
                    case "t2": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[2];
                        inputStream.read(bytes);
                        break;
                    case "o8": // todo - not implemented as it is not used in datatable as of now
                        bytes = new byte[8];
                        inputStream.read(bytes);
                        break;
                }
//                this.outputRow.add(this.fieldSeparator);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
//        this.outputRow.setLength(this.outputRow.length() - 1); // chop off trailing comma
//        this.outputRow.add("\n"); //new line after generating one row // todo - fix the newline character

        this.numRowsRead++;

//        if (numRowsRead==this.numRows){
//            this.outputRow.setLength(this.outputRow.length()-1);
//        }
        return outputRow;
    }

    public boolean hasNext() {
        return (this.numRowsRead < this.numRows);
    }

    public void close() {
        try {

        } finally {
            // iterate over all the file pointers and close them
            filePointers.forEach((String k, ArrayList<BufferedInputStream> a) -> {
                            if(a.size() == 2) {
                               try{
                                   if(a.get(0) !=null) {
                                       BufferedInputStream nn = a.get(0);
                                       nn.close();
                                   }
                               } catch (IOException e ){
                                   e.printStackTrace();
                               }
                                try{
                                    if(a.get(1) !=null) {
                                        BufferedInputStream nn = a.get(1);
                                        nn.close();
                                    }
                                } catch (IOException e ){
                                    e.printStackTrace();
                                }
                            }else{
                                try{
                                    if(a.get(0) !=null) {
                                        BufferedInputStream nn = a.get(0);
                                        nn.close();
                                    }
                                } catch (IOException e ){
                                    e.printStackTrace();
                                }
                            }
                    }
            );
            if (metaNffReader != null) {
                try {
                    metaNffReader.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    public String getHeader() {
        StringBuilder headerOutput = new StringBuilder();
        for (String k : this.metaNff.keySet()) {
            headerOutput.append(this.metaNff.get(k).get(2));
            headerOutput.append(",");
        }
        headerOutput.setLength(headerOutput.length() - 1);
        return headerOutput.toString();
    }

    public void getColumnNames() {
        colNames = new String[this.metaNff.keySet().size()];
        int i = 0;
        for (String key : this.metaNff.keySet()) {
            List values = this.metaNff.get(key);
            colNames[i] = (String) values.get(2);
            colNames[i] = trimQuotes(colNames[i]);
            i++;
        }
    }

    public void getColumnTypes() {
        isCategorical = new boolean[this.metaNff.keySet().size()];
        int i = 0;
        for (String key : this.metaNff.keySet()) {
            String type = this.metaNff.get(key).get(0);
            if (type.compareToIgnoreCase("s4") == 0 || type.compareToIgnoreCase("s8") == 0 || type.compareToIgnoreCase("sx") == 0)
                isCategorical[i] = true;
            i++;
        }
    }

    public void getLimits() {
        minima = new double[this.metaNff.keySet().size()];
        maxima = new double[this.metaNff.keySet().size()];
        int i = 0;
        for (String key : this.metaNff.keySet()) {
            List values = this.metaNff.get(key);
            minima[i] = Double.NaN;
            maxima[i] = Double.NaN;
            if (values.size() == 5 && values.get(3).toString().trim().length()!=0)
                minima[i] = Double.parseDouble((String) values.get(3));
            if (values.size() == 5 && values.get(4).toString().trim().length()!=0)
                maxima[i] = Double.parseDouble((String) values.get(4));
            i++;
        }
    }

    // Method to read signed and unsigned integer values fo various sizes and decode them
    private static long getI8(byte[] bytes) {
        long value = 0;
        byte m = bytes[bytes.length - 1];
        int msb = (m & 0xff) >> 7;
        // if msb = 1 then it is a negative number
        // if msb = 0 then it is a positive number
        if (msb == 1) {
            // Decode the original value from the 2's complement as it is a negative int
            for (int i = 0; i < bytes.length; i++) {
                bytes[i] = (byte) ~bytes[i]; // flip all the bits 0->1 & 1->0
                if (i == 0) value += (bytes[i] & 0x000000FF); // get the complemented decimal value back
                else value += (bytes[i] & 0x000000FF) << 8 * i;
            }
            // get the original decimal value = (value + 1) * -1
            value = (value + 1) * -1;
        } else {
            // Decode the positive int value
            for (int i = 0; i < bytes.length; i++) {
                if (i == 0) value += (bytes[i] & 0x000000FF); // get the decimal value back
                else value += (bytes[i] & 0x000000FF) << 8 * i;
            }
        }
        return value;
    }

    private static int getI(byte[] bytes) {
        int value = 0;
        byte m = bytes[bytes.length - 1];
        int msb = (m & 0xff) >> 7;
        // if msb = 1 then it is a negative number
        // if msb = 0 then it is a positive number
        if (msb == 1) {
            // Decode the original value from the 2's complement as it is a negative int
            for (int i = 0; i < bytes.length; i++) {
                bytes[i] = (byte) ~bytes[i]; // flip all the bits 0->1 & 1->0
                if (i == 0) value += (bytes[i] & 0x000000FF); // get the complemented decimal value back
                else value += (bytes[i] & 0x000000FF) << 8 * i;
            }
            // get the original decimal value = (value + 1) * -1
            value = (value + 1) * -1;
        } else {
            // Decode the positive int value
            for (int i = 0; i < bytes.length; i++) {
                if (i == 0) value += (bytes[i] & 0x000000FF); // get the decimal value back
                else value += (bytes[i] & 0x000000FF) << 8 * i;
            }
        }
        return value;
    }

    private static DataOffsetS4 readS4(BufferedInputStream v, BufferedInputStream dataBuffer, int fieldLength, long s4PreviousOffset, int s4count) throws IOException {

        //state variables for reading s4 type
        long s4CurrentOffset, s4Length;
        byte[] data = new byte[0], offsetBytes = new byte[fieldLength];

        // if it's the first byte, read twice - which would yield the first column
        if (s4PreviousOffset == -1 && s4count == 0) {

            v.read(offsetBytes);
            s4PreviousOffset = getI(offsetBytes);

            v.read(offsetBytes);
            s4CurrentOffset = getI(offsetBytes);
            s4Length = s4CurrentOffset - 1;

            // if the data is null/missing, only then the s4length will be -2
            if(s4Length==-2){
                data = null;
                s4PreviousOffset = s4CurrentOffset;
            }else {
                data = new byte[(int) s4Length];
                dataBuffer.read(data); // read the actual string
                s4PreviousOffset = s4CurrentOffset;
            }

            if (data != null) {
                return new DataOffsetS4(new String(data),s4PreviousOffset);
            } else {
                return new DataOffsetS4("",s4PreviousOffset);
            }
        }
        else {
            v.read(offsetBytes);
            s4CurrentOffset = getI(offsetBytes);
            if(s4PreviousOffset==-1){
                s4Length = s4CurrentOffset - 1;
            }else{
                s4Length = s4CurrentOffset - s4PreviousOffset;
            }

            if(s4Length<=-1){
                data = null;
                s4PreviousOffset = s4PreviousOffset;
            }else{
                data = new byte[(int) s4Length];
                dataBuffer.read(data);
                s4PreviousOffset = s4CurrentOffset;
            }

            if (data != null) {
                return new DataOffsetS4(new String(data),s4PreviousOffset);
            } else {
                return new DataOffsetS4("",s4PreviousOffset);
            }
        }
    }
}
