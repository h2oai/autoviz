package com.h2o;

import com.h2o.data.Table;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class Test {

    public Test() {
    }

    public void compute() {
        /*
         * @SuppressWarnings("unchecked") used in various classes because main.java.org.json.simple does not use Generics
         */
        Table inputTable;
        int inputCtr = 0;
        BufferedReader inputFileReader = null;
        BufferedReader outputFileReader = null;

        try {
            inputFileReader = new BufferedReader(new FileReader("src/test/java/com/h2o/scripts/inputJSON.txt"));
        } catch (FileNotFoundException e1) {
            e1.printStackTrace();
        }
        try {
            outputFileReader = new BufferedReader(new FileReader("src/test/java/com/h2o/scripts/outputJSON.txt"));
        } catch (FileNotFoundException e1) {
            e1.printStackTrace();
        }
        String inputJSON = null;

        /* generate random data */
//        PrintWriter writer = null;
//        try {
//            writer = new PrintWriter("/Users/lelandwilkinson/lw/Java/autoviz/library/src/test/java/com/h2o/data/outliers/chisquare_1.csv", "UTF-8");
//        } catch (Exception e) {
//        }
//        int p = 2;
//        writer.println("x");
//        for (int i = 0; i < 1000; i++) {
//            double x = Distributions.random(5,0,Distributions.CHISQUARE);
////            double y = Globals.random.nextGaussian();
//            if (i == 999)
//                writer.print(40.0);
//            else
//                writer.print(x);
//            writer.println();
//        }
//
//        writer.close();
        /* done generating */

        while ((inputJSON = readJSON(inputFileReader)) != null) {
            inputCtr++;
            if (inputJSON.startsWith("//")) {
                readJSON(outputFileReader);
                continue;
            }

            String results = "";
            try {
                results = Processor.getGraphics(inputJSON);
            } catch (FileNotFoundException err) {
               System.out.println("File not found at input: " + inputCtr);
               throw new AssertionError(err);
            }

            Map resultsJSONMap = Processor.parseJSON(results);

            if (resultsJSONMap != null) {
                String resultsJSONString = results;
                System.out.println(resultsJSONString);

                String testJSON = readJSON(outputFileReader);
                Map testJSONMap = Processor.parseJSON(testJSON);
                //				String testJSONString = testJSONMap.toString();
                //				System.out.println(testJSONString);
                try {
                    assertEquals(resultsJSONMap, testJSONMap);
                } catch (AssertionError err) {
                    System.out.println("Test failure at input: " + inputCtr);
                    throw err;
                }
            }
        }
    }

    private String readJSON(BufferedReader fileReader) {
        String record = null;
        try {
            record = fileReader.readLine();
        } catch (IOException e) {
            // nothing left to read;
        }
        return record;
    }

    @org.junit.Test
    public void test() {
        compute();
    }
}
