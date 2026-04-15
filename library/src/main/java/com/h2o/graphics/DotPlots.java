package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.DotplotsResult;
import com.h2o.results.OutliersResultIID;
import com.h2o.util.LinearScale;
import com.h2o.util.Sorts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("unchecked")
public class DotPlots {
    /* Wilkinson, L (1999). Dot plots. The American Statistician, 53, 276-281. */
    /* this version works for either numeric or string columns */
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String mark = "point";
    String jsonDialect = Parameters.VEGA;
    boolean isSeries = false;

    public DotPlots(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @SuppressWarnings("rawtypes")
    public DotplotsResult compute(Parameters parameters) {

        /* get parameters */
        int colIndex = -1;
        if (parameters != null) {
            if (parameters.digits != null)
                digits = parameters.digits;
            if (parameters.variable_name != null)
                colIndex = dataSource.getColIndex(parameters.variable_name);
            if (parameters.mark != null)
                mark = parameters.mark;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        if (colIndex < 0)
            throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " not found");

        if (dataSource.isCategorical()[colIndex])
            throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " is categorical");

        aggregatedTable = dataSource.getAggregatedTable(new int[]{colIndex});
        if (aggregatedTable == null)
            return null;

        aggregatedTable.sort(0);

        colIndex = 0;    // because we aggregated on only one column
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();

        boolean isAggregated = false;
        double total = 0.;
        double[] counts = new double[nRows];
        double[] x = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            x[i] = aggregatedTable.getDoubleValue(i, colIndex);
            double count = aggregatedTable.getCount(i);
            if (count > 1)
                isAggregated = true;
            counts[i] = count;
            total += count;
        }

        double[] dataLimits = aggregatedTable.getDataLimits(colIndex);
        Map<String, Double> xScale = LinearScale.compute(dataLimits, 10, .5);
        if (aggregatedTable.isIntegerColumn(colIndex) && dataLimits[1] - dataLimits[0] < 50) {
            xScale.put("scaleMin", dataLimits[0]);
            xScale.put("scaleMax", dataLimits[1]);
        } else {
            xScale = LinearScale.bestLinearScale(dataLimits);
        }
        double scaleMin = xScale.get("scaleMin");
        double scaleMax = xScale.get("scaleMax");
        double range = scaleMax - scaleMin;
        if (range == 0)
            range = 1;
        double[] xRaw = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            xRaw[i] = x[i];
            x[i] = (x[i] - scaleMin) / range;
        }

        /* h is bandwidth -- see Wilkinson paper */
        double h = .1 / Math.log(nRows + 10);
        int[] index = Sorts.indexedDoubleArraySort(x);
        /* z is location of last element in running tally */
        double z = Double.NEGATIVE_INFINITY;
        /* xValue is position on X axis of a dot stack; it is centered at average in x coordinates of all dots in stack */
        /* yValue is vertical position of a dot */
        Double xValue = 0.;
        Double yValue = 0.;

        List<Double> xCoordinates = new ArrayList<Double>();
        List<List<Integer>> stacks = new ArrayList();
        List<Integer> stack = null;

        for (int i = 0; i < nRows; i++) {
            if (Globals.isMissing(x[index[i]]))
                continue;
            if (x[index[i]] > z + h) {
                /* new x location is greater than x location of prior stack of dots */
                if (stack != null) {
                    /* add stack of dots to dotplot before starting new stack */
                    xValue /= stack.size(); // average of xValues in stack
                    xValue = Formatter.roundDouble(xValue, digits);
                    xCoordinates.add(xValue);
                    stacks.add(stack);
                }
                /* start new stack at new x location */
                stack = new ArrayList();
                stack.add(index[i]);
                z = x[index[i]];
                xValue = z;
                yValue = 0.;
            } else {
                stack.add(index[i]);
                xValue += x[index[i]]; // sum x values in stack so we can compute average x value in stack later
                yValue += h;    // bump up y value inside this stack
            }
        }
        /* take care of last stack */
        if (stack != null) {
            xValue /= stack.size(); // average of xValues in stack
            xValue = Formatter.roundDouble(xValue, digits);
            xCoordinates.add(xValue);
            stacks.add(stack);
        }

        String variableName = aggregatedTable.getColNames()[colIndex];
        if (jsonDialect.equals(Parameters.VEGA)) {
            Parameters parms = new Parameters();
            parms.variable_names = new ArrayList<String>();
            parms.variable_names.add(variableName);
            OutliersResultIID.Vega outliersResult = new OutliersResultIID().new Vega();

            DotplotsResult.Vega dotplotsResult = new DotplotsResult().new Vega();
            List<Double> xValues = new ArrayList<Double>();
            List<Double> stackCounts = new ArrayList();
            for (int i = 0; i < xCoordinates.size(); i++) {
                xValues.add(scaleMin + range * xCoordinates.get(i));
                double count = 0.;
                List<Integer> xStack = stacks.get(i);
                for (int j = 0; j < xStack.size(); j++) {
                    count += aggregatedTable.getCount(xStack.get(j));
                }
                stackCounts.add(count);
            }
            dotplotsResult.schema = Globals.VEGA_LITE_SCHEMA;
            List<Map<String, Object>> points = new ArrayList();
            double yMax = 1;
            for (int i = 0; i < xValues.size(); i++) {
                List<Integer> stackMembers = stacks.get(i);
                boolean isOutlier = checkForOutliers(outliersResult, stackMembers);
                if (isAggregated) {
                    double rawCount = stackCounts.get(i);
                    double proportion = rawCount / total;
                    int weightedCount = (int) (proportion * Globals.AGGREGATED_ROWS);
                    if (weightedCount < 1 || total < Globals.AGGREGATED_ROWS)
                        weightedCount = 1;
                    xValue = xValues.get(i);
                    for (int j = 0; j < weightedCount; j++) {
                        Map<String, Object> point = new HashMap();
                        point.put("x", Formatter.roundDouble(xValue, digits));
                        yValue = j * h + h / 2.0;
                        point.put("y", Formatter.roundDouble(yValue, digits));
                        point.put("count", Math.round(weightedCount));
                        point.put("type", "Normal");
                        if (isOutlier)
                            point.put("type", "Outlier");
                        points.add(point);
                    }
                    yMax = Math.max(yMax, yValue);
                } else {
                    xValue = xValues.get(i);
                    stack = stacks.get(i);
                    for (int j = 0; j < stack.size(); j++) {
                        yValue = j * h + h / 2.0;
                        Map<String, Object> point = new HashMap();
                        point.put("x", Formatter.roundDouble((double) xValue, digits));
                        point.put("y", Formatter.roundDouble((double) yValue, digits));
                        point.put("count", Math.round(counts[index[i]]));
                        point.put("type", "Normal");
                        if (isOutlier)
                            point.put("type", "Outlier");
                        points.add(point);
                    }
                }
            }
            dotplotsResult.data = new HashMap();
            dotplotsResult.data.put("values", points);
            dotplotsResult.mark = new HashMap();
            dotplotsResult.mark.put("type", mark);
            dotplotsResult.mark.put("filled", Boolean.valueOf(true));
            dotplotsResult.encoding = new HashMap();
            Map xAttributes = new HashMap();
            Map xAxisAttributes = new HashMap();
            xAxisAttributes.put("title", variableName);
            xAxisAttributes.put("grid", false);
            xAttributes.put("field", "x");
            xAttributes.put("type", "quantitative");
            xAttributes.put("axis", xAxisAttributes);
            dotplotsResult.encoding.put("x", xAttributes);
            Map yAttributes = new HashMap();
            yAttributes.put("axis", null);
            Map<String, List> scale = new HashMap();
            List minmax = new ArrayList();
            minmax.add(0);
            minmax.add(yMax);
            scale.put("domain", minmax);
            yAttributes.put("field", "y");
            yAttributes.put("type", "quantitative");
            yAttributes.put("scale", scale);
            dotplotsResult.encoding.put("y", yAttributes);
            Map colorAttributes = new HashMap();
            colorAttributes.put("field", "type");
            colorAttributes.put("type", "nominal");
            colorAttributes.put("legend", null);
            dotplotsResult.encoding.put("color", colorAttributes);
            return dotplotsResult;
        }
        return null;
    }

    private boolean checkForOutliers(OutliersResultIID.Vega outliersResult, List<Integer> stackMembers) {
        List rowIndices = outliersResult.row_indices;
        if (rowIndices == null)
            return false;
        for (int i = 0; i < rowIndices.size(); i++) {
            List outlierIndices = (List) rowIndices.get(i);
            for (int j = 0; j < outlierIndices.size(); j++) {
                int outlierIndex = (int) outlierIndices.get(j);
                for (int k = 0; k < stackMembers.size(); k++) {
                    int member = (int) stackMembers.get(k);
                    if (member == outlierIndex)
                        return true;
                }
            }
        }
        return false;
    }
}