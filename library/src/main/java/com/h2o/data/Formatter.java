package com.h2o.data;

import com.h2o.Globals;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.*;

public class Formatter {
    private static Set<String> missingValueSymbols = new HashSet<String>();

    static {
        missingValueSymbols.add("");
        missingValueSymbols.add(".");
        missingValueSymbols.add("*");
        missingValueSymbols.add("?");
        missingValueSymbols.add("-");
        missingValueSymbols.add("null");
        missingValueSymbols.add("NA");
        missingValueSymbols.add("NaN");
        missingValueSymbols.add("nan");
        missingValueSymbols.add("None");
    }

    private Formatter() {
    }

    public static String compressSpaces(String record) {
        return record.replaceAll(" {2,}", " ").trim();
    }

    public static String trimSpaces(String s) {
        return s.trim();
    }

    public static String trimQuotes(String s) {
        if (s.startsWith("\""))
            s = s.substring(1, s.length());
        if (s.endsWith("\""))
            s = s.substring(0, s.length() - 1);
        return s;
    }

    public static String[] splitRecord(String record, boolean removeQuotes, String separator, int nTableCols) {
        if (record == null || record.length() == 0)
            return new String[]{""};
        List<Object> cols = new ArrayList<Object>();
        boolean isUnquoted = true;
        int i0 = 0;
        record = compressSpaces(record);
        String field;
        for (int j = 0; j < record.length(); j++) {
            if (record.charAt(j) == '"')
                isUnquoted = !isUnquoted;
            if (isUnquoted) {
                if (record.substring(j, j + 1).equals(separator)) {
                    field = record.substring(i0, j);
                    field = trimSpaces(field);
                    if (removeQuotes)
                        field = trimQuotes(field);
                    cols.add(field);
                    i0 = j + 1;
                } else if (j == record.length() - 1) {
                    field = record.substring(i0, j + 1);
                    field = trimSpaces(field);
                    if (removeQuotes)
                        field = trimQuotes(field);
                    cols.add(field);
                }
            }
        }
        String[] fields = new String[nTableCols];
        Arrays.fill(fields, " ");
        fields[0] = "";
        for (int i = 0; i < nTableCols; i++) {
            if (i < cols.size())
                fields[i] = (String) cols.get(i);
        }
        return fields;
    }

    public static boolean isMissingValueSymbol(String s) {
        return missingValueSymbols.contains(s.toLowerCase().trim());
    }

    public static String parseNumber(String s) {
        if (s == null)
            return s;

        s = s.toLowerCase().trim();
        /* real number */
        Double x;
        try {
            x = Double.valueOf(s);
            return x.toString();
        } catch (NumberFormatException e2) {
            if (Formatter.isMissingValueSymbol(s))
                return ".";
            else
                return "categorical";
        }
    }

    public static Double roundDouble(Double x, int digits) {
        if (x == null || Globals.isMissing(x))
            return null;
        else
            return Double.parseDouble(Formatter.formatDoubleToString(x, digits));
    }

    public static void roundDoubles(List<Double> values, int digits) {
        for (int i = 0; i < values.size(); i++) {
            Double x = values.get(i);
            if (x == null || Globals.isMissing(x)) {
                values.set(i, null);
            } else {
                String s = Formatter.formatDoubleToString(x, digits);
                values.set(i, Double.parseDouble(s));
            }
        }
    }

    public static String formatDoubleToString(Double x, int digits) {
        if (x == 0)
            return "0";
        if (x == null || Globals.isMissing(x))
            return "null";
        boolean isScientific = useScientificNotation(x);
        if (digits < 0)
            isScientific = true;
        if (isScientific) {
            NumberFormat nf = NumberFormat.getInstance(Globals.locale);
            DecimalFormat df = (DecimalFormat) nf;
            df.applyPattern("0.##E0");
            return df.format(x);
        } else {
            BigDecimal bigDecimal = BigDecimal.valueOf(x);
            bigDecimal = bigDecimal.setScale(digits, RoundingMode.HALF_UP);
            return bigDecimal.toString();
        }
    }

    public static String formatIntegerToString(int x) {
        DecimalFormat df = (DecimalFormat) NumberFormat.getInstance();
        df.setGroupingUsed(false);
        return df.format(x);
    }

    public static boolean useScientificNotation(double data) {
        double ld = Math.abs(Math.log10(Math.abs(data)));
        if (ld < Globals.MAXDIGITS)
            return false;
        else
            return true;
    }
}
