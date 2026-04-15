package com.h2o;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.h2o.data.*;
import com.h2o.graphics.*;
import com.h2o.results.*;
import org.apache.commons.collections4.map.PassiveExpiringMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("unchecked")
public class Processor {

    public static PassiveExpiringMap<String,ArrayList<Object>> resultMap = new PassiveExpiringMap<>(300000); // 5 minutes cache;

    public static String getGraphics(String inputJSON) throws FileNotFoundException {
        DataSource dataSource = null;
        GsonBuilder builder = new GsonBuilder();
        builder.serializeSpecialFloatingPointValues();
        builder.serializeNulls();
        Gson gson = builder.create();
        Map<String, Object> jsonMap = new HashMap<>();
        jsonMap = (Map<String, Object>) gson.fromJson(inputJSON, jsonMap.getClass());
        Map<String, Object> dataMap = new HashMap();
        if (jsonMap != null)
            dataMap = (Map) jsonMap.get("data");
        String uri = "";
        if (dataMap != null)
            uri = dataMap.get("uri").toString();

        File f = new File(uri);
        if (!f.exists()) {
            throw new FileNotFoundException("File " + uri + " not found.");
        }

        if (uri.endsWith("csv")) {
            dataSource = new CSVDataSource(uri);
        } else if (uri.endsWith("bin")) {
            dataSource = new NFFDataSource(uri);
            if(dataSource.getFileHeader().length!=6){
                return "IncompatibleNFF";
            }
        } else if (uri.endsWith("json")) {
            dataSource = new H2ODataSource(uri);
        } else if (uri.endsWith("agg")){
            dataSource = new DatatableDataSource(uri);
        } else {
            dataSource = new CSVDataSource(uri);
        }
        Map<String, Object> graphicMap = (Map) jsonMap.get("graphic");
        String graphType = "";
        String parametersJsonString = "";
        if (graphicMap != null) {
            graphType = (String) graphicMap.get("type");
            Map<String, Object> parametersMap = (Map) graphicMap.get("parameters");
            if (parametersMap != null)
                parametersJsonString = gson.toJson(graphicMap.get("parameters"));//.toString();
        }
        Parameters graphParameters = null;
        if (parametersJsonString != null); // todo - should there be a check for empty strings & mistyped semicolon ?
        graphParameters = gson.fromJson(parametersJsonString, Parameters.class);

        // If the visualization for the same set of args already computed then use the cached version.
        if(resultMap.containsKey(graphType) && resultMap.get(graphType).get(2).equals(uri)) {
            if(parametersJsonString!=null && !parametersJsonString.isEmpty()){
                Parameters cachedParam = (Parameters)resultMap.get(graphType).get(0); //parameter
                if (cachedParam != null && cachedParam.equals(graphParameters)) {
                    return gson.toJson(resultMap.get(graphType).get(1)); // the result object
                }
            }else{
                return gson.toJson(resultMap.get(graphType).get(1));
            }
        }

        Map<String, Object> resultsJSONMap = computeGraphics(graphType, graphParameters, dataSource);
        ArrayList<Object> resultToCache = new ArrayList<>();
        resultToCache.add(graphParameters);
        resultToCache.add(resultsJSONMap);
        resultToCache.add(uri);

        resultMap.put(graphType, resultToCache);
        return gson.toJson(resultsJSONMap);
    }

    public static Map<String, Object> parseJSON(String inputJSONString) {
        GsonBuilder builder = new GsonBuilder();
        builder.serializeSpecialFloatingPointValues();
        builder.serializeNulls();
        Gson gson = builder.create();
        Map<String, Object> inputJSONMap = null;
        try {
            Map<String, Object> jsonMap = new HashMap<>();
            inputJSONMap = (Map<String, Object>) gson.fromJson(inputJSONString, jsonMap.getClass());
        } catch (Exception e) {
            e.printStackTrace();
        }
        return inputJSONMap;
    }

    private static Map<String, Object> computeGraphics(String graphType, Parameters graphParameters, DataSource dataSource) {
        Map<String, Object> results = new JSONMap();
        if (dataSource.getNumRows() < 2)
            return results;
        if (graphType.equalsIgnoreCase(Parameters.JSON_SCALES)) {
            NiceScales scales = new NiceScales();
            NiceScaleResult scalesResults = scales.compute(graphParameters);
            results.put(Parameters.JSON_SCALES, scalesResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_STATS)) {
            Stats stats = new Stats(dataSource);
            StatsResult statsResults = stats.compute(graphParameters);
            results.put(Parameters.JSON_STATS, statsResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_BAR_CHART)) {
            BarCharts barCharts = new BarCharts(dataSource);
            BarChartsResult barResults = barCharts.compute(graphParameters);
            results.put(Parameters.JSON_BAR_CHART, barResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_PIE_CHART)) {
            PieCharts pieCharts = new PieCharts(dataSource);
            PieChartsResult pieResults = pieCharts.compute(graphParameters);
            results.put(Parameters.JSON_PIE_CHART, pieResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_HISTOGRAM)) {
            Histograms histograms = new Histograms(dataSource);
            HistogramsResult histogramResults = histograms.compute(graphParameters);
            results.put(Parameters.JSON_HISTOGRAM, histogramResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_SCATTERPLOT)) {
            Scatterplots scatterplots = new Scatterplots(dataSource);
            ScatterplotsResult scatterplotsResults = scatterplots.compute(graphParameters);
            results.put(Parameters.JSON_SCATTERPLOT, scatterplotsResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_LINEAR_REGRESSION)) {
            LinearRegressions linearRegressions = new LinearRegressions(dataSource);
            LinearRegressionsResult linearRegressionResults = linearRegressions.compute(graphParameters);
            results.put(Parameters.JSON_LINEAR_REGRESSION, linearRegressionResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_LOESS_REGRESSION)) {
            LoessRegressions loessRegressions = new LoessRegressions(dataSource);
            LoessRegressionsResult loessRegressionResults = loessRegressions.compute(graphParameters);
            results.put(Parameters.JSON_LOESS_REGRESSION, loessRegressionResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_DOTPLOT)) {
            DotPlots dotPlots = new DotPlots(dataSource);
            DotplotsResult dotplotsResults = dotPlots.compute(graphParameters);
            results.put(Parameters.JSON_DOTPLOT, dotplotsResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_PARALLELCOORDINATES_PLOT)) {
            ParallelCoordinates parallelCoordinates = new ParallelCoordinates(dataSource);
            ParallelCoordinatesResult parallelCoordinatesResults = parallelCoordinates.compute(graphParameters);
            results.put(Parameters.JSON_PARALLELCOORDINATES_PLOT, parallelCoordinatesResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_OUTLIERS)) {
            Outliers outliers = new Outliers(dataSource);
            OutliersResult outlierResults = outliers.compute(graphParameters);
            results.put(Parameters.JSON_OUTLIERS, outlierResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_HEATMAP)) {
            Heatmaps heatmap = new Heatmaps(dataSource);
            HeatmapsResult heatmapResults = heatmap.compute(graphParameters);
            results.put(Parameters.JSON_HEATMAP, heatmapResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_NETWORK)) {
            Networks network = new Networks(dataSource);
            NetworksResult networkResults = network.compute(graphParameters);
            results.put(Parameters.JSON_NETWORK, networkResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_AUTOCORRELATION_PLOT)) {
            Autocorrelations autocorrelations = new Autocorrelations(dataSource);
            AutocorrelationsResult autocorrelationsResults = autocorrelations.compute(graphParameters);
            results.put(Parameters.JSON_AUTOCORRELATION_PLOT, autocorrelationsResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_DISTRIBUTION_PLOT)) {
            DistributionPlots dplots = new DistributionPlots(dataSource);
            DistributionPlotsResult dplotResults = dplots.compute(graphParameters);
            results.put(Parameters.JSON_DISTRIBUTION_PLOT, dplotResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_PRINCIPAL_COMPONENTS_PLOT)) {
            PrincipalComponents pc = new PrincipalComponents(dataSource);
            PrincipalComponentsResult pcResults = pc.compute(graphParameters);
            results.put(Parameters.JSON_PRINCIPAL_COMPONENTS_PLOT, pcResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_SCATTERPLOT_MATRIX)) {
            ScatterplotMatrix sm = new ScatterplotMatrix(dataSource);
            ScatterplotMatrixResult smResults = sm.compute(graphParameters);
            results.put(Parameters.JSON_SCATTERPLOT_MATRIX, smResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_TABLE_PLOT)) {
            TablePlots tp = new TablePlots(dataSource);
            TablePlotsResult tpResults = tp.compute(graphParameters);
            results.put(Parameters.JSON_TABLE_PLOT, tpResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_BOXPLOT)) {
            BoxPlots bp = new BoxPlots(dataSource);
            BoxPlotsResult bpResults = bp.compute(graphParameters);
            results.put(Parameters.JSON_BOXPLOT, bpResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_AUTOVIZ)) {
            AutoViz av = new AutoViz(dataSource);
            AutoVizResult avResults = av.compute(graphParameters);
            results.put(Parameters.JSON_AUTOVIZ, avResults);
        } else if (graphType.equalsIgnoreCase(Parameters.JSON_TRANSFORMATIONS)) {
            Transformations ca = new Transformations(dataSource);
            TransformationsResult caResults = ca.compute(graphParameters);
            results.put(Parameters.JSON_TRANSFORMATIONS, caResults);
        }

        return results;
    }

    public static List<Map<String, Object>> errorReport(String message) {
        /* no longer used because we are not sending error messages directly to vis server JSON output */
        List<Map<String, Object>> error = new ArrayList<Map<String, Object>>();
        Map<String, Object> map = new JSONMap();
        map.put("error", message);
        error.add(map);
        return error;
    }
}
