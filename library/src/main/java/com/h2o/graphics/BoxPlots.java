package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.BoxPlotsResult;
import com.h2o.util.EDA;
import com.h2o.util.LinearScale;
import com.h2o.util.Sorts;

import java.util.*;

public class BoxPlots {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String jsonDialect = Parameters.VEGA;
    Boolean isTransposed = false;
    String mark = Parameters.JSON_BOXPLOT;

    public BoxPlots(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public BoxPlotsResult compute(Parameters parameters) {
        /* get parameters */
        int boxIndex = -1;
        int grpIndex = -1;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.variable_name != null)
                boxIndex = dataSource.getColIndex(parameters.variable_name);
            if (parameters.group_variable_name != null)
                grpIndex = dataSource.getColIndex(parameters.group_variable_name);
            if (parameters.transpose != null)
                isTransposed = parameters.transpose;
            if (parameters.mark != null)
                mark = parameters.mark;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (boxIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " not found");

        String[] colNames = dataSource.getColNames();
        String groupVariableName = "group";
        String boxVariableName = colNames[boxIndex];
        int[] colIndices = new int[]{boxIndex};
        if (grpIndex >= 0) {
            groupVariableName = colNames[grpIndex];
            colIndices = new int[]{grpIndex, boxIndex};
        }
        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null)
            return null;

        boxIndex = 0;
        if (grpIndex >= 0) {
            grpIndex = 0;
            boxIndex = 1;
        }
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();

        if (aggregatedTable.isCategorical()[boxIndex])
            throw new IllegalArgumentException("cannot do a boxplot on a categorical variable");

        double[] dataLimits = aggregatedTable.getDataLimits(boxIndex);
        Map<String, Double> scale = LinearScale.bestLinearScale(dataLimits);
        double scaleMin = scale.get("scaleMin");
        double scaleMax = scale.get("scaleMax");
        double range = scaleMax - scaleMin;
        if (range == 0) {
            range = 1;
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            BoxPlotsResult.Vega boxPlotsResult = new BoxPlotsResult().new Vega();
            boxPlotsResult.schema = Globals.VEGA_LITE_SCHEMA;
            Map<String, Object> boxplots = computeBoxes(boxIndex, grpIndex, groupVariableName);
            List<Map> boxplotsList = new ArrayList(boxplots.values());
            boxPlotsResult.data = new LinkedHashMap();
            boxPlotsResult.data.put("values", boxplotsList);

            String xField = "y";
            String yField = "group";
            String xType = "quantitative";
            String yType = "nominal";
            String xAxisLabel = boxVariableName;
            String yAxisLabel = groupVariableName;
            List<Object> xValues = new ArrayList<Object>();
            List<Object> yValues = new ArrayList<Object>();
            List<Double> counts = new ArrayList();
            for (int i = 0; i < nRows; i++) {
                double count = aggregatedTable.getCount(i);
                counts.add(count);
                if (grpIndex >= 0) {
                    String s = aggregatedTable.getStringValue(i, grpIndex);
                    yValues.add(s);
                } else {
                    yValues.add("group");
                }
                Double x = aggregatedTable.getDoubleValue(i, boxIndex);
                if (Globals.isMissing(x))
                    x = null;
                else
                    x = Formatter.roundDouble(x, digits);
                yValues.add(x);
            }
            String horizontal = "x";
            String vertical = "y";
            String horizontal2 = "x2";
            if (isTransposed) {
                if (jsonDialect.equals(Parameters.VEGA)) {
                    horizontal = "y";
                    vertical = "x";
                    horizontal2 = "y2";
                }
            }
            boxPlotsResult.encoding = new LinkedHashMap();

            Map yMap = new LinkedHashMap();
            yMap.put("field", yField);
            yMap.put("type", yType);
            yMap.put("title", null);
            boxPlotsResult.encoding.put(vertical, yMap);

            boxPlotsResult.layer = new ArrayList();
            /* whiskers */
                Map<String, Object> markMap1 = new LinkedHashMap();
                markMap1.put("type", "rule");
                Map<String, Map> element1 = new LinkedHashMap();
                element1.put("mark", markMap1);
                Map<String, Map> encodingMap1 = new LinkedHashMap();
                Map xMap1 = new LinkedHashMap();
                xMap1.put("field", "lower");
                xMap1.put("type", "quantitative");
                Map scaleMap = new LinkedHashMap();
                scaleMap.put("zero", false);
                xMap1.put("scale", scaleMap);
                xMap1.put("title", null);
                Map x2Map1 = new LinkedHashMap();
                x2Map1.put("field", "upper");
                encodingMap1.put(horizontal, xMap1);
                encodingMap1.put(horizontal2, x2Map1);
                element1.put("encoding", encodingMap1);
                boxPlotsResult.layer.add(element1);

                /* box */
            Map<String, Object> markMap2 = new LinkedHashMap();
            markMap2.put("type", "bar");
            markMap2.put("size", 14);
            Map<String, Map> element2 = new LinkedHashMap();
            element2.put("mark", markMap2);
            Map<String, Map> encodingMap2 = new LinkedHashMap();
            Map xMap2 = new LinkedHashMap();
            xMap2.put("field", "q1");
            xMap2.put("type", "quantitative");
            Map x2Map2 = new LinkedHashMap();
            x2Map2.put("field", "q3");
            encodingMap2.put(horizontal, xMap2);
            encodingMap2.put(horizontal2, x2Map2);
            Map colorMap2 = new LinkedHashMap();
            colorMap2.put("field", "group");
            colorMap2.put("type", "nominal");
            colorMap2.put("legend", null);
            encodingMap2.put("color", colorMap2);
            element2.put("encoding", encodingMap2);
            boxPlotsResult.layer.add(element2);

            /* median */
            Map<String, Object> markMap3 = new LinkedHashMap();
            markMap3.put("type", "tick");
            markMap3.put("color", "white");
            markMap3.put("size", 14);
            Map<String, Map> element3 = new LinkedHashMap();
            element3.put("mark", markMap3);
            Map<String, Map> encodingMap3 = new LinkedHashMap();
            Map xMap3 = new LinkedHashMap();
            xMap3.put("field", "median");
            xMap3.put("type", "quantitative");
            encodingMap3.put(horizontal, xMap3);
            element3.put("encoding", encodingMap3);
            boxPlotsResult.layer.add(element3);

            /* outliers */
            Map<String, List> transformMap = new LinkedHashMap();
            Map<String, Object> flattenMap = new LinkedHashMap();
            List outliersList = new ArrayList();
            outliersList.add("outliers");
            flattenMap.put("flatten", outliersList);
            List flattenList = new ArrayList();
            flattenList.add(flattenMap);
            transformMap.put("transform", flattenList);
            Map<String, Object> markMap4 = new LinkedHashMap();
            markMap4.put("type", "point");
            markMap4.put("style", "boxplot-outliers");
            Map<String, Object> element4 = new LinkedHashMap();
            element4.put("transform", flattenList);
            element4.put("mark", markMap4);
            Map<String, Map> encodingMap4 = new LinkedHashMap();
            Map xMap4 = new LinkedHashMap();
            xMap4.put("field", "outliers");
            xMap4.put("type", "quantitative");
            encodingMap4.put(horizontal, xMap4);
            element4.put("encoding", encodingMap4);
            boxPlotsResult.layer.add(element4);

            return boxPlotsResult;
        }

        return null;
    }

    private Map<String, Object> computeBoxes(int boxIndex, int grpIndex, String groupVariableName) {
        int depth = 3;
        Map<String, List<double[]>> dataMap = new TreeMap<String, List<double[]>>();
        List<double[]> groupedData;
        int wtIndex = 1;
        for (int i = 0; i < nRows; i++) {
            double[] row = new double[]{aggregatedTable.getDoubleValue(i, boxIndex), aggregatedTable.getCount(i), i};
            if (grpIndex >= 0)
                groupVariableName = aggregatedTable.getStringValue(i, grpIndex);
            if (!dataMap.containsKey(groupVariableName)) {
                groupedData = new ArrayList<double[]>();
                groupedData.add(row);
                dataMap.put(groupVariableName, groupedData);
            } else {
                groupedData = dataMap.get(groupVariableName);
                groupedData.add(row);
            }
        }
        int nGroups = dataMap.size();
        Object[] keys = dataMap.keySet().toArray();
        Map<String, Object> boxes = new TreeMap<String, Object>();
        for (int k = 0; k < nGroups; k++) {
            String key = (String) keys[k];
            groupedData = dataMap.get(key);
            int n = groupedData.size();
            double[] y = new double[n];
            double[] wt = new double[n];
            for (int i = 0; i < n; i++) {
                y[i] = groupedData.get(i)[0];
                wt[i] = groupedData.get(i)[wtIndex];
            }
            double[][] depths = EDA.letterValues(y, wt, depth);
            double median = depths[0][0];
            double lowerHinge = depths[0][1];
            double upperHinge = depths[1][1];
            double hingeSpread = upperHinge - lowerHinge;
            double lowerInnerFence = lowerHinge - 1.5 * hingeSpread;
            double upperInnerFence = upperHinge + 1.5 * hingeSpread;
            double lowerOuterFence = lowerHinge - 3.0 * hingeSpread;
            double upperOuterFence = upperHinge + 3.0 * hingeSpread;
            double lowerAdjacentValue = 0;
            double upperAdjacentValue = 0;

            List<Double> outliers = new ArrayList<Double>();
            List<Double> extremeOutliers = new ArrayList<Double>();
            int[] index = Sorts.indexedDoubleArraySort(y);
            for (int i = 0; i < n; i++) {
                if (y[index[i]] < lowerOuterFence)
                    extremeOutliers.add(y[index[i]]);
                else if (y[index[i]] < lowerInnerFence)
                    outliers.add(y[index[i]]);
                if (y[index[i]] >= lowerInnerFence) {
                    lowerAdjacentValue = y[index[i]];
                    break;
                }
            }
            for (int i = n - 1; i > 0; i--) {
                if (y[index[i]] > upperOuterFence)
                    extremeOutliers.add(y[index[i]]);
                else if (y[index[i]] > upperInnerFence)
                    outliers.add(y[index[i]]);
                if (y[index[i]] <= upperInnerFence) {
                    upperAdjacentValue = y[index[i]];
                    break;
                }
            }
            Map<String, Object> box = new LinkedHashMap<String, Object>();
            if (jsonDialect.equals(Parameters.VEGA)) {
                box.put("group", key);
                box.put("lower", Formatter.roundDouble(lowerAdjacentValue, digits));
                box.put("q1", Formatter.roundDouble(lowerHinge, digits));
                box.put("median", Formatter.roundDouble(median, digits));
                box.put("q3", Formatter.roundDouble(upperHinge, digits));
                box.put("upper", Formatter.roundDouble(upperAdjacentValue, digits));
                for (int ko = 0; ko < extremeOutliers.size(); ko++)
                    outliers.add(extremeOutliers.get(ko));
                box.put("outliers", outliers);
                boxes.put(key, box);

            }
        }
        return boxes;
    }
}