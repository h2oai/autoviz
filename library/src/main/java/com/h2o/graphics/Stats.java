package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Formatter;
import com.h2o.data.Table;
import com.h2o.results.StatsResult;

import java.util.ArrayList;
import java.util.List;

public class Stats {
	DataSource dataSource;
	Table table;
	Table aggregatedTable;
	int digits = Globals.DIGITS;
	int nRows, nCols;
	boolean returnData;

	public Stats(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	public StatsResult compute(Parameters parameters) {
		nCols = dataSource.getNumCols();

		/* get parameters */
		if (parameters != null) {
			if (parameters.digits > 0)
				digits = parameters.digits;
			if (parameters.data == true)
				returnData = true;
		}

		int[] colIndices = new int[nCols];
		for (int j = 0; j < nCols; j++)
			colIndices[j] = j;

		aggregatedTable = dataSource.getAggregatedTable(colIndices);
		if (aggregatedTable == null)
			return null;
		nRows = aggregatedTable.getNumRows();
		nCols = aggregatedTable.getNumCols();

		String[] colNames = aggregatedTable.getColNames();
		boolean[] isCategorical = aggregatedTable.isCategorical;
		List<String> varNames = new ArrayList<String>();
		List<Boolean> isCategoricalColumn = new ArrayList<Boolean>();
		List<List<Object>> columns = new ArrayList<List<Object>>();
		for (int j = 0; j < nCols; j++) {
			varNames.add(colNames[j]);
			isCategoricalColumn.add(isCategorical[j]);
			if (returnData) {
				List<Object> column = new ArrayList<Object>();
				for (int i = 0; i < nRows; i++) {
					if (isCategorical[j]) {
						column.add(aggregatedTable.getStringValue(i, j));
					} else {
						column.add(i, Formatter.roundDouble(aggregatedTable.getDoubleValue(i, j), digits));
					}
				}
				columns.add(column);
			}
		}
		StatsResult stat = new StatsResult();
		stat.number_of_rows = nRows;
		stat.number_of_columns = nCols;
		stat.column_names = varNames;
		stat.column_is_categorical = isCategoricalColumn;
		if (columns.size() > 0)
			stat.columns = columns;
		return stat;
	}
}