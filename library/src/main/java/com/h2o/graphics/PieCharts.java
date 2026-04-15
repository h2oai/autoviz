package com.h2o.graphics;

import com.h2o.Globals;
import com.h2o.Parameters;
import com.h2o.data.DataSource;
import com.h2o.data.Table;
import com.h2o.results.PieChartsResult;

import java.util.*;

public class PieCharts {
	DataSource dataSource;
	Table table;
	Table aggregatedTable;
	int digits = Globals.DIGITS;
	int nRows, nCols;
	String jsonDialect = Parameters.VEGA;

	public PieCharts(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	public PieChartsResult compute(Parameters parameters) {
		/* get parameters */
		int colIndex = -1;
		if (parameters != null) {
			if (parameters.variable_name != null)
				colIndex = dataSource.getColIndex(parameters.variable_name);
			if (parameters.digits > 0)
				digits = parameters.digits;
			if (parameters.json_dialect != null)
				jsonDialect = parameters.json_dialect;
		}

		if (colIndex < 0)
			throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " not found");

		aggregatedTable = dataSource.getAggregatedTable(new int[] {colIndex});
		if (aggregatedTable == null)
			return null;

		colIndex = 0;	// because we aggregated on only one column
        nRows = aggregatedTable.getNumRows();
        nCols = aggregatedTable.getNumCols();

		double[] counts = new double[nRows];
		double totalCounts = 0;
		for (int i = 0; i < nRows; i++) {
			double count = aggregatedTable.getCount(i);
			counts[i] = count;
			totalCounts += count;
		}

		List<Double> proportions = new ArrayList<Double>();
		List<String> pieLabels = new ArrayList<String>();
		String[] cats = aggregatedTable.getCategories(colIndex);
		if (cats == null)
			throw new IllegalArgumentException(Parameters.JSON_VARIABLE_NAME + " is not categorical");

		double[] binCounts = new double[cats.length];
		for (int i = 0; i < nRows; i++) {
			int binIndex = 0;
			String s = aggregatedTable.getStringValue(i, colIndex);
			if (s.length() == 0)
				continue;
			for (int k = 0; k < cats.length; k++) {
				if (s.equals(cats[k])) {
					binIndex = k;
					break;
				}
			}
			binCounts[binIndex] += counts[i];
		}
		for (int k = 0; k < cats.length; k++) {
			pieLabels.add(cats[k]);
			proportions.add(binCounts[k] / totalCounts);
		}
		if (jsonDialect.equals(Parameters.VEGA)) {
			PieChartsResult.Vega pieChartsResult = new PieChartsResult().new Vega();
			pieChartsResult.schema = Globals.VEGA_LITE_SCHEMA;
			pieChartsResult.config = new HashMap();
			Map view = new HashMap();
			view.put("stroke", "");
			pieChartsResult.config.put("view", view);
			pieChartsResult.width = 200;
			pieChartsResult.height = 200;
			pieChartsResult.projection = new HashMap();
			pieChartsResult.projection.put("type","azimuthalEquidistant");
			pieChartsResult.projection.put("rotate", new Integer[] {0, 90, 0});
			Map<String, Object> values = new HashMap();
			values.put("type", "FeatureCollection");
			List<Map> features = new ArrayList();
			Double degrees1 = 0.;
			Double degrees2 = 0.;
			for (int k = 0; k < pieLabels.size(); k++) {
				degrees1 += proportions.get(k) * 360.;
				Map<String, Object> feature = new HashMap();
				feature.put("type", "Feature");
				Map<String, Object> geometry = new HashMap();
				geometry.put("type", "Polygon");
				List<List<Double>> coordinates = new ArrayList();
				coordinates.add(new ArrayList(Arrays.asList(0, 90)));
				coordinates.add(new ArrayList(Arrays.asList(degrees1, -89.9)));
				coordinates.add(new ArrayList(Arrays.asList(degrees2, -89.9)));
				coordinates.add(new ArrayList(Arrays.asList(0, 90)));
				degrees2 = degrees1;
				List coord = new ArrayList();
				coord.add(coordinates);
				geometry.put("coordinates", coord);
				feature.put("geometry", geometry);
				Map<String, String> properties = new HashMap();
				properties.put("cat", pieLabels.get(k));
				feature.put("properties", properties);
				features.add(feature);
			}
			values.put("features", features);
			pieChartsResult.data = new HashMap();
			pieChartsResult.data.put("values", values);
			Map<String, String> format = new HashMap();
			format.put("type", "json");
			format.put("property", "features");
			pieChartsResult.data.put("format", format);
			pieChartsResult.mark = new HashMap();
			pieChartsResult.mark.put("type", "geoshape");
			pieChartsResult.mark.put("stroke", "#fff");
			pieChartsResult.encoding = new HashMap();
			Map colorAttributes = new HashMap();
			colorAttributes.put("field", "properties.cat");
			colorAttributes.put("type", "nominal");
			Map legendAttributes = new HashMap();
			legendAttributes.put("title", null);
			colorAttributes.put("legend", legendAttributes);
			colorAttributes.put("sort", null);
			pieChartsResult.encoding.put("color", colorAttributes);
			return pieChartsResult;
		}
		return null;
	}
}
