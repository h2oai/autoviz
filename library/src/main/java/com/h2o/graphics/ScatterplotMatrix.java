package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Table;
import com.h2o.results.ScatterplotMatrixResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ScatterplotMatrix {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    int digits = Globals.DIGITS;
    int nRows, nCols;
    String mark = "point";
    String jsonDialect = Parameters.VEGA;

    public ScatterplotMatrix(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public ScatterplotMatrixResult compute(Parameters parameters) {

        /* get parameters */
        int xColIndex = -1;
        int yColIndex = -1;

        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.digits > 0)
                digits = parameters.digits;
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.mark != null)
                mark = parameters.mark;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (digits < 0 || digits > 10)
            throw new IllegalArgumentException("illegal number of digits requested");

        /* We eliminate categorical variables */
        nCols = dataSource.getNumCols();
        boolean[] isCategorical = dataSource.isCategorical();
        List<Integer> colList = new ArrayList<Integer>();
        List<String> varNames = new ArrayList<String>();
        if (selectedVariables == null) {
            for (int j = 0; j < nCols; j++) {
                if (isCategorical[j])
                    continue;
                String varName = dataSource.getColNames()[j];
                varNames.add(varName);
                colList.add(j);
            }
        } else {
            for (int j = 0; j < selectedVariables.size(); j++) {
                String varName = selectedVariables.get(j);
                int index = dataSource.getColIndex(varName);
                if (index < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
                if (isCategorical[index])
                    throw new IllegalArgumentException("cannot use categorical variable in principal components");
                varNames.add(varName);
                colList.add(index);
            }
        }

        int nVars = colList.size();
        if (nVars < 1)
            return null;

        int[] colIndices = new int[nVars];
        for (int i = 0; i < nVars; i++)
            colIndices[i] = colList.get(i);

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null || aggregatedTable.getNumRows() > Globals.AGGREGATED_ROWS || aggregatedTable.getNumCols() > Globals.AGGREGATED_ROWS)
            return null;
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();

        double[] counts = new double[nRows];
        for (int i = 0; i < nRows; i++) {
            counts[i] = aggregatedTable.getCount(i);
        }

        if (jsonDialect.equals(Parameters.VEGA)) {
            ScatterplotMatrixResult.Vega scatterplotMatrixResult = new ScatterplotMatrixResult().new Vega();
            scatterplotMatrixResult.schema = Globals.VEGA_LITE_SCHEMA;
            scatterplotMatrixResult.repeat = new HashMap();
            scatterplotMatrixResult.repeat.put("row", varNames);
            scatterplotMatrixResult.repeat.put("column", varNames);
            scatterplotMatrixResult.spec = new HashMap();
            Map<String, List> data = new HashMap();
            List<Object> values = new ArrayList();
            for (int i = 0; i < nRows; i++) {
                Map<String, Object> row = new HashMap();
                for (int j = 0; j < varNames.size(); j++) {
                    row.put(varNames.get(j), aggregatedTable.getDoubleValue(i, j));
                }
                values.add(row);
            }
            data.put("values", values);
            scatterplotMatrixResult.spec.put("data", data);
            Map<String, Object> markSpec = new HashMap();
            markSpec.put("type", mark);
            markSpec.put("size", (int) (25. / varNames.size()));
            scatterplotMatrixResult.spec.put("mark", markSpec);
            scatterplotMatrixResult.spec.put("width", (int) (400. / varNames.size()));
            scatterplotMatrixResult.spec.put("height", (int) (400. / varNames.size()));
            Map<String, Object> repeat = new HashMap();
            repeat.put("spacing", 0);
            scatterplotMatrixResult.config = new HashMap();
            scatterplotMatrixResult.config.put("concat", repeat);
            Map<String, Object> encoding = new HashMap();
            Map<String, String> xrep = new HashMap();
            xrep.put("repeat", "column");
            Map<String, Object> xTag = new HashMap();
            xTag.put("field", xrep);
            xTag.put("type", "quantitative");
            encoding.put("x", xTag);
            Map<String, String> yrep = new HashMap();
            yrep.put("repeat", "row");
            Map<String, Object> yTag = new HashMap();
            yTag.put("field", yrep);
            yTag.put("type", "quantitative");
            encoding.put("y", yTag);
//            Map<String, Object> color = new HashMap();
//            Map<String, Object> condition = new HashMap();
//            condition.put("field", "Origin");
//            condition.put("type", "nominal");
//            color.put("condition", condition);
//            color.put("value", "grey");
//            encoding.put("color", color);
            scatterplotMatrixResult.spec.put("encoding", encoding);
            return scatterplotMatrixResult;
        }
        return null;
    }
}