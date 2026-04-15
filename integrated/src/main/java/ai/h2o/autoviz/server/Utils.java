package ai.h2o.autoviz.server;

public class Utils {
    public static String convertNaNs(String output) {
        return output.replaceAll("NaN", "null");
    }

    public static String convertInfinity(String output) {
        output = output.replaceAll("(?<!\\w)inf(?!\\w)", "null");
        return output.replaceAll("(?<!\\w)Infinity(?!\\w)", "null");
    }

    public static String convertNegativeInfinity(String output) {
        output = output.replaceAll("(?<!\\w)-inf(?!\\w)", "null");
        return output.replaceAll("(?<!\\w)-Infinity(?!\\w)", "null");
    }

    public static String[] convertNaNs(String[] input) {
        String[] output = new String[input.length];
        int i = 0;
        for (String s : input) {
            output[i] = s.replaceAll("(?<!\\w)NaN(?!\\w)", "null");
            i++;
        }
        return output;
    }

    public static String[] convertInfinity(String[] input) {
        String[] output = new String[input.length];
        int i = 0;
        for (String s : input) {
            s = s.replaceAll("(?<!\\w)inf(?!\\w)", "null");
            s = s.replaceAll("(?<!\\w)Infinity(?!\\w)", "null");
            output[i] = s;
            i++;
        }
        return output;
    }

    public static String[] convertNegativeInfinity(String[] input) {
        String[] output = new String[input.length];
        int i = 0;
        for (String s : input) {
            s = s.replaceAll("(?<!\\w)-inf(?!\\w)", "null");
            s = s.replaceAll("(?<!\\w)-Infinity(?!\\w)", "null");
            output[i] = s;
            i++;
        }
        return output;
    }
}
