package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Table;
import com.h2o.results.LoessRegressionsResult;
import com.h2o.results.OutliersResult;
import com.h2o.results.OutliersResultIID;
import com.h2o.results.OutliersResultSeries;
import com.h2o.util.Distributions;
import com.h2o.util.Statistics;
import org.apache.commons.lang3.NotImplementedException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Outliers {
    DataSource dataSource;
    Table table;
    Table aggregatedTable;
    boolean isSeries;
    int nRows, nCols;
    int digits = Globals.DIGITS;
    String jsonDialect = Parameters.VEGA;

    public Outliers(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public OutliersResult compute(Parameters parameters) {

        /* get parameters */
        double alpha = Globals.ALPHA001;
        List<String> selectedVariables = null;
        if (parameters != null) {
            if (parameters.variable_names != null)
                selectedVariables = parameters.variable_names;
            if (parameters.variable_name != null) {
                selectedVariables = new ArrayList<String>();
                selectedVariables.add(parameters.variable_name);
            }
            if (parameters.alpha != null)
                alpha = parameters.alpha;
            if (parameters.json_dialect != null)
                jsonDialect = parameters.json_dialect;
        }

        if (alpha < Globals.FUZZ || alpha > .999)
            throw new IllegalArgumentException("illegal value of alpha");

        int[] colIndices = null;
        int nVars = 0;
        if (selectedVariables == null) {
            nVars = dataSource.getNumCols();
            colIndices = new int[nVars];
            for (int j = 0; j < nVars; j++)
                colIndices[j] = j;
        } else {
            nVars = selectedVariables.size();
            colIndices = new int[nVars];
            for (int j = 0; j < nVars; j++) {
                String varName = selectedVariables.get(j);
                colIndices[j] = dataSource.getColIndex(varName);
                if (colIndices[j] < 0)
                    throw new IllegalArgumentException("unable to locate variable in dataset");
            }
        }

        aggregatedTable = dataSource.getAggregatedTable(colIndices);
        if (aggregatedTable == null)
            return null;

        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();
        boolean[] isCategorical = aggregatedTable.isCategorical;
        String[] colNames = aggregatedTable.getColNames();
        colIndices = new int[nVars];
        int nc = 0;
        for (int j = 0; j < nVars; j++) {
            if (isCategorical[j] || colNames[j].equals(Globals.COUNT_COLUMN_NAME))
                continue;
            colIndices[j] = nc;
            nc++;
        }
        nVars = nc;
        if (nVars < 1)
            return null;

        ArrayList<Integer>[] members = (ArrayList<Integer>[]) new ArrayList[nRows];
        for (int i = 0; i < nRows; i++) {
            members[i] = aggregatedTable.memberIndices.get(i);
        }

        List<List<Integer>> outlierIndices;
        double[] nearestNeighborDistances = null;

        isSeries = aggregatedTable.isSeriesColumn(colIndices[0]);
        if (isSeries) {
            LoessRegressions loessRegressions = new LoessRegressions(dataSource);
            loessRegressions.isLookingForOutliers = true;
            Parameters loessParameters = new Parameters();
            loessParameters.bandwidth = .05;
            loessParameters.x_variable_name = "index";
            loessParameters.y_variable_name = colNames[colIndices[0]];
            loessParameters.json_dialect = jsonDialect;
            if (jsonDialect.equals(Parameters.VEGA)) {
                LoessRegressionsResult.Vega loessRegressionsResult =
                        (LoessRegressionsResult.Vega) loessRegressions.compute(loessParameters);
                if (loessRegressionsResult != null) {
                    OutliersResultSeries.Vega outliersResult = new OutliersResultSeries().new Vega();
                    outliersResult.schema = Globals.VEGA_LITE_SCHEMA;
                    outliersResult.data = loessRegressionsResult.data;
                    outliersResult.layer = loessRegressionsResult.layer;
                    return outliersResult;
                }
            }
        } else if (nVars == 1) {
            /* univariate outliers */
            /* note that data[.][0] are in sorted order because Aggregator bins values for 1DContinuous */
            double[][] data = new double[nRows][1];
            for (int i = 0; i < nRows; i++) {
                data[i][0] = aggregatedTable.getDoubleValue(i, colIndices[0]);
            }
            Statistics.unitize(data);
            nearestNeighborDistances = computeDistancesToNearestNeighbor(data);
            double bound = Distributions.outlierUpperBound(nearestNeighborDistances, null, alpha);
            outlierIndices = indexUnivariateOutliers(nearestNeighborDistances, bound, members);
            if (jsonDialect.equals(Parameters.VEGA)) {
                OutliersResultIID.Vega outliersResult = new OutliersResultIID().new Vega();
                if (outlierIndices != null && outlierIndices.size() > 0) {
                    // TODO: Create dotplot in vega with outliers
                    throw new NotImplementedException(
                            "Vega-lite visualization for univariate outliers will be added in future releases"
                    );
                }
            }

            return null;
        } else {
            /* multivariate outliers */
            double[][] data = new double[nRows][nVars];
            for (int j = 0; j < nVars; j++) {
                for (int i = 0; i < nRows; i++) {
                    data[i][j] = aggregatedTable.getDoubleValue(i, colIndices[j]);
                }
            }
            Statistics.unitize(data);
            nearestNeighborDistances = computeDistancesToNearestNeighbor(data);
            double bound = Distributions.outlierUpperBound(nearestNeighborDistances, null, alpha);
            outlierIndices = indexMultivariateOutliers(nearestNeighborDistances, bound);
            if (jsonDialect.equals(Parameters.VEGA)) {
                OutliersResultIID.Vega outliersResult = new OutliersResultIID().new Vega();
                if (outlierIndices != null && outlierIndices.size() > 0) {
                    // TODO: Create dotplot in vega with outliers
                    throw new NotImplementedException(
                            "Vega-lite visualization for multivariate outliers will be added in future releases"
                    );
                }
            }

            return null;
        }
        return null;
    }

    private List<List<Integer>> indexUnivariateOutliers(double[] nearestNeighborDistances, double bound,
                                                        List<Integer>[] nonEmptyMembers) {
        List<List<Integer>> outlierIndices = new ArrayList<List<Integer>>();
        if (Globals.isMissing(bound))
            return outlierIndices;
        for (int i = 0; i < nearestNeighborDistances.length; i++) {
            if (nearestNeighborDistances[i] > bound) {
                List<Integer> members = nonEmptyMembers[i];
                outlierIndices.add(members);
            }
        }
        return outlierIndices;
    }

    private List<List<Integer>> indexMultivariateOutliers(double[] nearestNeighborDistances, double bound) {
        List<List<Integer>> outlierIndices = new ArrayList<List<Integer>>();
        if (Globals.isMissing(bound))
            return outlierIndices;
        for (int i = 0; i < nearestNeighborDistances.length; i++) {
            if (nearestNeighborDistances[i] > bound) {
                List<Integer> member = new ArrayList<Integer>();
                if (aggregatedTable.memberIndices != null)
                    member = aggregatedTable.memberIndices.get(i);
                else
                    member.add(Integer.valueOf(i));
                outlierIndices.add(member);
            }
        }
        return outlierIndices;
    }

    private double[] computeDistancesToNearestNeighbor(double[][] data) {
        int n = data.length;
        double[] distancesToNearestNeighbor = new double[n];
        for (int i = 0; i < n; i++)
            distancesToNearestNeighbor[i] = findDistanceToNearestNeighbor(data, i);
        return distancesToNearestNeighbor;
    }

    private double findDistanceToNearestNeighbor(double[][] x, int index) {
        double[] exemplar = x[index];
        double smallestDistance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < x.length; i++) {
            if (i == index)
                continue;
            double[] e = x[i];
            double d = Statistics.distance(e, exemplar, Statistics.SQUARED_EUCLIDEAN);
            if (d < smallestDistance) {
                smallestDistance = d;
            }
        }
        return smallestDistance;
    }
}