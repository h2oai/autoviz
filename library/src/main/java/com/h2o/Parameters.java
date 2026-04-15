package com.h2o;

import java.util.List;

public class Parameters {
	/* Names */
	public static final String VEGA = "Vega";
	public static final String JSON_DATA = "data";
	public static final String JSON_RECTANGULAR = "rectangular";
	public static final String JSON_SYMMETRIC = "symmetric";
	public static final String JSON_URI = "uri";
	public static final String JSON_STATS = "stats";
	public static final String JSON_SCALES = "scales";
	public static final String JSON_VARIABLE_NAME = "variable_name";
	public static final String JSON_VARIABLE_NAMES = "variable_names";
	public static final String JSON_X_VARIABLE_NAME = "x_variable_name";
	public static final String JSON_Y_VARIABLE_NAME = "y_variable_name";
	public static final String JSON_SORT_VARIABLE_NAME = "sort_variable_name";
	public static final String JSON_COUNT_VARIABLE_NAME = "count_variable_name";
	public static final String JSON_AUTOVIZ = "autoviz";
	public static final String JSON_PIE_CHART = "pie_chart";
	public static final String JSON_BAR_CHART = "bar_chart";
	public static final String JSON_HISTOGRAM = "histogram";
	public static final String JSON_BOXPLOT = "boxplot";
	public static final String JSON_SCATTERPLOT = "scatterplot";
	public static final String JSON_DOTPLOT = "dotplot";
	public static final String JSON_SCATTERPLOT_MATRIX = "scatterplot_matrix";
	public static final String JSON_PARALLELCOORDINATES_PLOT = "parallel_coordinates_plot";
	public static final String JSON_PRINCIPAL_COMPONENTS_PLOT = "principal_components_plot";
	public static final String JSON_LINEAR_REGRESSION = "linear_regression";
	public static final String JSON_LOESS_REGRESSION = "loess_regression";
	public static final String JSON_NUMBER_OF_BARS = "number_of_bars";
	public static final String JSON_NUMBER_OF_COMPONENTS = "number_of_components";
	public static final String JSON_OUTLIERS = "outliers";
	public static final String JSON_HEATMAP = "heatmap";
	public static final String JSON_TABLE_PLOT = "table_plot";
	public static final String JSON_PEARSON = "Pearson";
	public static final String JSON_SPEARMAN = "Spearman";
	public static final String JSON_COVARIANCE = "Covariance";
	public static final String JSON_PRE = "PRE";
	public static final String JSON_NETWORK = "network";
	public static final String JSON_AUTOCORRELATION_PLOT = "autocorrelation_plot";
	public static final String JSON_ACF = "acf";
	public static final String JSON_PACF = "pacf";
	public static final String JSON_CCF = "ccf";
	public static final String JSON_DISTRIBUTION_PLOT = "distribution_plot";
	public static final String JSON_PROBABILITY_PLOT = "probability_plot";
	public static final String JSON_QUANTILE_PLOT = "quantile_plot";
	public static final String JSON_NORMAL = "normal";
	public static final String JSON_UNIFORM = "uniform";
	public static final String JSON_GRAPHIC = "graphic";
	public static final String JSON_PARAMETERS = "parameters";
	public static final String JSON_ID = "id";
	public static final String JSON_NAME = "name";
	public static final String JSON_SOURCE = "source";
	public static final String JSON_TARGET = "target";
	public static final String JSON_WEIGHT = "weight";
	public static final String JSON_UNUSUAL = "unusual";
	public static final String JSON_CORRELATED = "correlated";
	public static final String JSON_SKEWED = "skewed";
	public static final String JSON_GAPS = "gaps";
	public static final String JSON_TRANSFORMATIONS = "transformations";
	public static final String JSON_RECOMMENDATIONS = "recommendations";
	public static final String JSON_UNBALANCED = "unbalanced";
	public static final String JSON_ZEROS = "zeros";
	public static final String JSON_MISSING = "missing";
	public static final String JSON_SPIKES = "spikes";
	public static final String JSON_DISPARATE = "disparate";
	public static final String JSON_HETEROSCEDASTIC = "heteroscedastic";
	public static final String JSON_NO_GROUP_VARIABLE = "no_group_variable";
	public static final String JSON_POINT = "point";
	public static final String JSON_BAR = "bar";
	public static final String JSON_LINE = "line";

	/* Values */
	public List<String> variable_names;
	public String graphic;
	public String uri;
	public String stats;
	public String variable_name;
	public String x_variable_name;
	public String y_variable_name;
	public List<String> y_variable_names;
	public String sort_variable_name;
	public String group_variable_name;
	public String count_variable_name;
	public String histogram;
	public String scatterplot;
	public String json_dialect; // Only "Vega" supported ATM
	public String subtype; // type of graphic
	public String distribution; // distribution used for probability plots
	public String matrix_type; // rectangular, symmetric heatmap
	public String transformation = "none";  // none, square_root, log, inverse
	public String mark = null;
	public Integer maximum_number_of_plots = 10; // maximum number of plots of each type in AutoViz
	public Integer number_of_components = 2; // number of principal components
	public Integer digits = 2; // number of digits to print in JSON
	public Integer number_of_bars = -1; // number of bars for histogram
	public Double bandwidth; // bandwidth for smoothers
	public Double alpha = .01; // critical value for significance tests (e.g. outliers)
	public Double data_min; // minimum value of data to be plotted on a scale
	public Double data_max; // maximum value of data to be plotted on a scale
	public Integer number_of_ticks = 0; // number of tick marks on a scale
	public Boolean data = false;
	public Boolean normalize = false;
	public Boolean permute = false;
	public Boolean missing = false;
	public Boolean sort = false;
	public Boolean transpose = false;
	public Boolean cluster = false;

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (o == null || getClass() != o.getClass()) return false;

		Parameters that = (Parameters) o;

		if (variable_names != null ? !variable_names.equals(that.variable_names) : that.variable_names != null)
			return false;
		if (graphic != null ? !graphic.equals(that.graphic) : that.graphic != null) return false;
		if (uri != null ? !uri.equals(that.uri) : that.uri != null) return false;
		if (stats != null ? !stats.equals(that.stats) : that.stats != null) return false;
		if (variable_name != null ? !variable_name.equals(that.variable_name) : that.variable_name != null)
			return false;
		if (x_variable_name != null ? !x_variable_name.equals(that.x_variable_name) : that.x_variable_name != null)
			return false;
		if (y_variable_name != null ? !y_variable_name.equals(that.y_variable_name) : that.y_variable_name != null)
			return false;
		if (y_variable_names != null ? !y_variable_names.equals(that.y_variable_names) : that.y_variable_names != null)
			return false;
		if (sort_variable_name != null ? !sort_variable_name.equals(that.sort_variable_name) : that.sort_variable_name != null)
			return false;
		if (group_variable_name != null ? !group_variable_name.equals(that.group_variable_name) : that.group_variable_name != null)
			return false;
		if (count_variable_name != null ? !count_variable_name.equals(that.count_variable_name) : that.count_variable_name != null)
			return false;
		if (histogram != null ? !histogram.equals(that.histogram) : that.histogram != null) return false;
		if (scatterplot != null ? !scatterplot.equals(that.scatterplot) : that.scatterplot != null) return false;
		if (json_dialect != null ? !json_dialect.equals(that.json_dialect) : that.json_dialect != null) return false;
		if (subtype != null ? !subtype.equals(that.subtype) : that.subtype != null) return false;
		if (distribution != null ? !distribution.equals(that.distribution) : that.distribution != null) return false;
		if (matrix_type != null ? !matrix_type.equals(that.matrix_type) : that.matrix_type != null) return false;
		if (maximum_number_of_plots != null ? !maximum_number_of_plots.equals(that.maximum_number_of_plots) : that.maximum_number_of_plots != null)
			return false;
		if (number_of_components != null ? !number_of_components.equals(that.number_of_components) : that.number_of_components != null)
			return false;
		if (transformation != null ? !transformation.equals(that.transformation) : that.transformation != null) return false;
		if (mark != null ? !mark.equals(that.mark) : that.mark != null) return false;
		if (digits != null ? !digits.equals(that.digits) : that.digits != null) return false;
		if (number_of_bars != null ? !number_of_bars.equals(that.number_of_bars) : that.number_of_bars != null)
			return false;
		if (bandwidth != null ? !bandwidth.equals(that.bandwidth) : that.bandwidth != null) return false;
		if (alpha != null ? !alpha.equals(that.alpha) : that.alpha != null) return false;
		if (data_min != null ? !data_min.equals(that.data_min) : that.data_min != null) return false;
		if (data_max != null ? !data_max.equals(that.data_max) : that.data_max != null) return false;
		if (number_of_ticks != null ? !number_of_ticks.equals(that.number_of_ticks) : that.number_of_ticks != null)
			return false;
		if (data != null ? !data.equals(that.data) : that.data != null) return false;
		if (normalize != null ? !normalize.equals(that.normalize) : that.normalize != null) return false;
		if (permute != null ? !permute.equals(that.permute) : that.permute != null) return false;
		if (missing != null ? !missing.equals(that.missing) : that.missing != null) return false;
		if (transpose != null ? !transpose.equals(that.transpose) : that.transpose != null) return false;
		return sort != null ? sort.equals(that.sort) : that.sort == null;
	}

	@Override
	public int hashCode() {
		int result = variable_names != null ? variable_names.hashCode() : 0;
		result = 31 * result + (graphic != null ? graphic.hashCode() : 0);
		result = 31 * result + (uri != null ? uri.hashCode() : 0);
		result = 31 * result + (stats != null ? stats.hashCode() : 0);
		result = 31 * result + (variable_name != null ? variable_name.hashCode() : 0);
		result = 31 * result + (x_variable_name != null ? x_variable_name.hashCode() : 0);
		result = 31 * result + (y_variable_name != null ? y_variable_name.hashCode() : 0);
		result = 31 * result + (y_variable_names != null ? y_variable_names.hashCode() : 0);
		result = 31 * result + (sort_variable_name != null ? sort_variable_name.hashCode() : 0);
		result = 31 * result + (group_variable_name != null ? group_variable_name.hashCode() : 0);
		result = 31 * result + (count_variable_name != null ? count_variable_name.hashCode() : 0);
		result = 31 * result + (histogram != null ? histogram.hashCode() : 0);
		result = 31 * result + (scatterplot != null ? scatterplot.hashCode() : 0);
		result = 31 * result + (json_dialect != null ? json_dialect.hashCode() : 0);
		result = 31 * result + (subtype != null ? subtype.hashCode() : 0);
		result = 31 * result + (distribution != null ? distribution.hashCode() : 0);
		result = 31 * result + (transformation != null ? transformation.hashCode() : 0);
		result = 31 * result + (mark != null ? mark.hashCode() : 0);
		result = 31 * result + (matrix_type != null ? matrix_type.hashCode() : 0);
		result = 31 * result + (maximum_number_of_plots != null ? maximum_number_of_plots.hashCode() : 0);
		result = 31 * result + (number_of_components != null ? number_of_components.hashCode() : 0);
		result = 31 * result + (digits != null ? digits.hashCode() : 0);
		result = 31 * result + (number_of_bars != null ? number_of_bars.hashCode() : 0);
		result = 31 * result + (bandwidth != null ? bandwidth.hashCode() : 0);
		result = 31 * result + (alpha != null ? alpha.hashCode() : 0);
		result = 31 * result + (data_min != null ? data_min.hashCode() : 0);
		result = 31 * result + (data_max != null ? data_max.hashCode() : 0);
		result = 31 * result + (number_of_ticks != null ? number_of_ticks.hashCode() : 0);
		result = 31 * result + (data != null ? data.hashCode() : 0);
		result = 31 * result + (normalize != null ? normalize.hashCode() : 0);
		result = 31 * result + (permute != null ? permute.hashCode() : 0);
		result = 31 * result + (missing != null ? missing.hashCode() : 0);
		result = 31 * result + (sort != null ? sort.hashCode() : 0);
		return result;
	}
}
