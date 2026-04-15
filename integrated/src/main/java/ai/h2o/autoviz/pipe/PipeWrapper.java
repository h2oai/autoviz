package ai.h2o.autoviz.pipe;

import ai.h2o.autoviz.models.VisualizationV3;
import com.google.gson.Gson;
import com.h2o.Processor;
import com.h2o.Parameters;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.ThreadContext;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

public class PipeWrapper {

    static VisualizationV3 vis;
    static String visualizationName;

    public static void runVisualizations(String visName, String inputJson) throws Exception { // todo fix Exception

        VisualizationV3 visualization = new VisualizationV3();
        String s = Processor.getGraphics(inputJson);

        if(s.compareTo("IncompatibleNFF")==0){
            PipeWrapper.visualizationName = "IncompatibleNFF";
        }else {
            Gson gson = new Gson();
            Map<String, Object> map = new HashMap<>();
            map = (Map<String, Object>) gson.fromJson(s, map.getClass());
            visualization.output = gson.toJson(map.get(visName));
            PipeWrapper.vis = visualization;
            visualizationName = visName;
        }
    }

    public static String convertNaNs(String output) {
        return output.replaceAll("NaN", "null");
    }

    public static String convertInfinity(String output) {
        output = output.replaceAll("inf", "null");
        return output.replaceAll("Infinity", "null");
    }

    public static String convertNegativeInfinity(String output) {
        output = output.replaceAll("-inf", "null");
        return output.replaceAll("-Infinity", "null");
    }

    public static String[] convertNaNs(String[] input) {
        String[] output = new String[input.length];
        int i = 0;
        for (String s : input) {
            output[i] = s.replaceAll("NaN", "null");
            i++;
        }
        return output;
    }

    public static String[] convertInfinity(String[] input) {
        String[] output = new String[input.length];
        int i = 0;
        for (String s : input) {
            s = s.replaceAll("inf", "null");
            s = s.replaceAll("Infinity", "null");
            output[i] = s;
            i++;
        }
        return output;
    }

    public static String[] convertNegativeInfinity(String[] input) {
        String[] output = new String[input.length];
        int i = 0;
        for (String s : input) {
            s = s.replaceAll("-inf", "null");
            s = s.replaceAll("-Infinity", "null");
            output[i] = s;
            i++;
        }
        return output;
    }

    public static void main(String[] args) {

        if (args.length > 0 && args[0].compareTo("-version") == 0) {
            Package pkg = PipeWrapper.class.getPackage();
            System.out.println(pkg.getImplementationTitle());
            System.out.println("Version (" + pkg.getImplementationVersion() + ")");
            System.out.println("Vendor (" + pkg.getImplementationVendor() + ")");
            return;
        }

        Long timeout = 5L * 60000; // default timeout of 5 minutes
        if(args.length > 0 && args[0].compareTo("-version")!=0){
            try {
                if(args.length==2){
                    timeout = Long.parseLong(args[0]) * 60000; // user specified timeout - convert minutes to milliseconds
                }
            }catch (NumberFormatException e){
                ErrorJson errorJson = new ErrorJson();
                errorJson.error = "Timeout value in config.toml needs to be Numeric, but a String was passed.";
                Gson gson = new Gson();
                String output = gson.toJson(errorJson);
                System.out.println(output);
                System.out.println();
            }
        }
        int count = 0;
        Scanner scanner = new Scanner(System.in);
        String line;
        int numberOfRequests = 0;
        while (scanner.hasNext()) {
            numberOfRequests++;
            if(numberOfRequests > 100){
                ErrorJson errorJson = new ErrorJson();
                errorJson.error = "Lots of Visualization requests pending to be computed. Aborting";
                Gson gsonAbort = new Gson();
                String output = gsonAbort.toJson(errorJson);
                System.out.println(output);
                System.out.println();
                System.exit(-1);
                // bail out - on the next call, a new instance of the visual server will be instantiated
            }

            line = scanner.nextLine();
            Logger logger = LogManager.getLogger(PipeWrapper.class);
            try {

                Gson gson = new Gson();
                RpcJsonRead rpc = gson.fromJson(line, RpcJsonRead.class);
                String visName = rpc.req.graphic.type;
                String inputJson = gson.toJson(rpc.req);

                // Set the log file path
                Path logFile = Paths.get(rpc.req.data.uri).getParent().resolve("autoviz.log");
                ThreadContext.put("VIS_LOGS_PATH", logFile.toString());
                logger = LogManager.getLogger(PipeWrapper.class);

                if (logFile.toFile().length() <= 4096 && count == 0) {
                    Package pkg = PipeWrapper.class.getPackage();
                    logger.info("|| Version:" + pkg.getImplementationVersion());
                    logger.info("|| Vendor:" + pkg.getImplementationVendor());
                    count++;
                }

                logger.info("|| TIMEOUT configured for visualizations  || " + timeout.toString());
                logger.info("|| REQUEST from procsy || " + line + " ||");
                // Return the serialized JSON back to procsy server
                logger.info("|| VISUALIZATION to process || " + visName + " ||");

                Thread thread = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            runVisualizations(visName, inputJson);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                });
                thread.start();
                long endTimeMillis;
                if(visName.equalsIgnoreCase(Parameters.JSON_AUTOVIZ) ||
                        visName.equalsIgnoreCase(Parameters.JSON_PARALLELCOORDINATES_PLOT) ||
                        visName.equalsIgnoreCase(Parameters.JSON_NETWORK) ||
                        visName.equalsIgnoreCase(Parameters.JSON_HEATMAP)){
                    endTimeMillis = System.currentTimeMillis() + timeout; // wait for 5 minutes max for vis to finish
                }else{
                   endTimeMillis =  System.currentTimeMillis() + timeout; // for other visualization, wait for max 3 min
                }
                                                                    // todo - can make this timeout configurable.
                while (thread.isAlive()) {
                    if (System.currentTimeMillis() > endTimeMillis) {
                        ErrorJson errorJson = new ErrorJson();
                        errorJson.error = "Visualization took too long and hence aborting.";
                        Gson gsonAbort = new Gson();
                        String output = gsonAbort.toJson(errorJson);
                        System.out.println(output);
                        System.out.println();

                        // bail out - on the next call, a new instance of the visual server will be instantiated
                        System.exit(-1);
                        break; // todo - fix for exit
                    }
                    try {
                        Thread.sleep(500);
                    }
                    catch (InterruptedException t) {}
                }

                if(PipeWrapper.visualizationName.compareTo("IncompatibleNFF")==0){
                    String errorMessage = "Visual server called on Old NFF Incompatible format";
                    logger.error("|| EXCEPTION message propagated to the invoking process (procsy) || " + errorMessage + " ||");
                    ErrorJson errorJson = new ErrorJson();
                    errorJson.error = errorMessage;
                    String output = gson.toJson(errorJson);
                    System.out.println(output);
                    System.out.println();

                }else{
                    VisualizationV3 vis = PipeWrapper.vis;
                    logger.info("|| VISUALIZATION json computed for || " + visName + " ||");
                    String output = vis.output;
                    output = convertNaNs(output);
                    output = convertNegativeInfinity(output);
                    output = convertInfinity(output);
                    System.out.println(output);
                    System.out.println();
                    logger.info("|| RESPONSE sent back to procsy for visualization || " + visualizationName + " || " + output + " ||");
                }
            } catch (Exception e) {
                logger.error("|| EXCEPTION message propagated to the invoking process (procsy) || " + e + " || at || "
                        + e.getStackTrace() + " ||");
                ErrorJson errorJson = new ErrorJson();
                errorJson.error = e.getStackTrace()[0].toString();
                Gson gson = new Gson();
                String output = gson.toJson(errorJson);
                System.out.println(output);
                System.out.println();

            }
        }
    }

    // Classes to serialize/deserialize JSON params passed in and out

    public class Graphic1 {
        public String type;
        Parameters parameters;
    }

    public class Data1 {
        public String uri;
    }

    public class Request {
        public Graphic1 graphic;
        public Data1 data;
    }

    public class RpcJsonRead {
        public Request req;
        public String timeout;
    }

    public static class ErrorJson {
        public String error;
    }


}
