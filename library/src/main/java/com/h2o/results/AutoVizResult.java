package com.h2o.results;

import java.util.List;
import java.util.Map;

public class AutoVizResult {
	public Map<String, List<String[]>> scatterplots;
	public Map<String, List<String>> barcharts;
	public Map<String, List<String>> histograms;
	public Map<String, List<String[]>> boxplots;
	public Map<String, OutliersResult> outliers;
	public Map<String, AutocorrelationsResult> autocorrelations;
	public TransformationsResult transformations;
	public PrincipalComponentsResult biplot;
}
