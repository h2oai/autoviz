package ai.h2o.autoviz.server;

import ai.h2o.autoviz.models.VisualizationV3;
import com.google.gson.Gson;
import com.h2o.Parameters;
import com.h2o.Processor;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.ThreadContext;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.*;

import static ai.h2o.autoviz.server.Utils.*;

public class RequestHandler implements HttpHandler {

    private static final String HEADER_ALLOW = "Allow";
    private static final String HEADER_CONTENT_TYPE = "Content-Type";

    private static final Charset CHARSET = StandardCharsets.UTF_8;

    private static final int STATUS_OK = 200;
    private static final int STATUS_METHOD_NOT_ALLOWED = 405;
    private static final int STATUS_BAD_REQUEST = 400;

    private static final int NO_RESPONSE_LENGTH = -1;

    private static final String METHOD_POST = "POST";

    private long timeout;
    private long dropSize;

    public RequestHandler() {
        this(30 * 60 * 1000, 0);
    }

    public RequestHandler(long timeout, long dropSize) {
        this.timeout = timeout;
        this.dropSize = dropSize;
    }

    public void handle(HttpExchange t) throws IOException {

        try {
            final Headers headers = t.getResponseHeaders();
            final String requestMethod = t.getRequestMethod().toUpperCase();
            String response = "{}";

            switch (requestMethod) {
                case METHOD_POST:
                    final InputStream body = t.getRequestBody();
                    Scanner scanner = new Scanner(body).useDelimiter("\\A");

                    if (scanner.hasNext()) {
                        String inputJson = scanner.next();
                        System.out.println(inputJson);
                        try {
                            response = handleRequest(inputJson);
                        } catch (Exception e) {
                            ErrorJson errorJson = new ErrorJson();
                            errorJson.error = e.getStackTrace()[0].toString();
                            Gson gson = new Gson();
                            response = gson.toJson(errorJson);
                            System.out.println(response);

                        }
                    } else {
                        headers.set(HEADER_ALLOW, METHOD_POST);
                        t.sendResponseHeaders(STATUS_BAD_REQUEST, NO_RESPONSE_LENGTH);
                        System.out.println("Wrong request format");
                        break;
                    }

                    headers.set(HEADER_CONTENT_TYPE, String.format("application/json; charset=%s", CHARSET));
                    final byte[] rawResponseBody = response.getBytes(CHARSET);
                    if (this.dropSize > 0 && rawResponseBody.length > dropSize) {
                        response = "{}";
                        t.sendResponseHeaders(STATUS_OK, response.getBytes(CHARSET).length);
                        t.getResponseBody().write(response.getBytes(CHARSET));
                    } else {
                        t.sendResponseHeaders(STATUS_OK, rawResponseBody.length);
                        t.getResponseBody().write(rawResponseBody);
                    }
                    break;
                default:
                    headers.set(HEADER_ALLOW, METHOD_POST);
                    t.sendResponseHeaders(STATUS_METHOD_NOT_ALLOWED, NO_RESPONSE_LENGTH);
                    System.out.println("HTTP Method not allowed");
                    break;
            }
        } finally {
            t.close();
        }
    }

    private String handleRequest(String req) {
        Gson gson = new Gson();
        RpcJsonRead rpc = gson.fromJson(req, RpcJsonRead.class);
        String visName = rpc.req.graphic.type;
        String inputJson = gson.toJson(rpc.req);
        String outputJson = "{}";

        Path dataFile = Paths.get(rpc.req.data.uri);
        // Set the log file path
        ThreadContext.put("VIS_LOGS_PATH", dataFile.getParent().resolve("autoviz.log").toString());
        Logger logger = LogManager.getLogger(ai.h2o.autoviz.server.Server.class);

        if (!Files.exists(dataFile)) {
            String errorMessage = "|| ERROR || File " + rpc.req.data.uri + " does not exist ||";
            logger.error(errorMessage);
            System.out.println("File " + rpc.req.data.uri + " does not exist!");
            ErrorJson errorJson = new ErrorJson();
            errorJson.error = errorMessage;
            return gson.toJson(errorJson);
        }

        logger.info("|| REQUEST from procsy || " + req + " ||");
        logger.info("|| VISUALIZATION to process || " + visName + " ||");

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Callable<VisualizationV3> callable = () -> runVisualizations(visName, inputJson);
        Future<VisualizationV3> future = executor.submit(callable);
        executor.shutdown();

        try {
            VisualizationV3 vis = future.get(timeout, TimeUnit.MILLISECONDS);
            if (vis == null) {
                throw new Exception("Visualization for " + visName + " has failed");
            }

            logger.info("|| VISUALIZATION json computed for || " + visName + " ||");
            outputJson = vis.output;
            outputJson = convertNaNs(outputJson);
            outputJson = convertNegativeInfinity(outputJson);
            outputJson = convertInfinity(outputJson);
            logger.info("|| RESPONSE || " + visName + " || " + outputJson + " ||");
        } catch (TimeoutException e) {
            String errorMessage = "|| ERROR || Visualization took too long, hence aborting ||";
            logger.error(errorMessage);
            ErrorJson errorJson = new ErrorJson();
            errorJson.error = errorMessage;
            outputJson = gson.toJson(errorJson);
        } catch (Exception e) {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            logger.error("|| ERROR || " + sw.toString() + " ||");
            ErrorJson errorJson = new ErrorJson();
            errorJson.error = sw.toString();
            outputJson = gson.toJson(errorJson);
        }

        System.out.println(outputJson);
        System.out.println();
        return outputJson;
    }

    private VisualizationV3 runVisualizations(String visName, String inputJson) throws Exception {
        VisualizationV3 visualization = new VisualizationV3();
        String s = Processor.getGraphics(inputJson);

        if(s.compareTo("IncompatibleNFF")==0){
            throw new Exception("Visual server called on Old NFF Incompatible format");
        }else {
            Gson gson = new Gson();
            Map<String, Object> map = new HashMap<>();
            map = (Map<String, Object>) gson.fromJson(s, map.getClass());
            visualization.output = gson.toJson(map.get(visName));
            return visualization;
        }
    }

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
    }

    public static class ErrorJson {
        public String error;
    }

}
