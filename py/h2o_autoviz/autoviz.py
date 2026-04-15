# Copyright 2017-2026 H2O.ai, Inc. All rights reserved.
"""This module provides a Python interface to Autoviz visualization library.

As core logic of the visualizations is implemented in Java, this module
is using the JPype library to access the Java classes directly from Python,
without the need of passing the arguments through the webserver.
"""

from __future__ import annotations

import json
import os
from typing import Any
from typing import Callable

import jpype
import jpype.imports

from h2o_autoviz import defaults
from h2o_autoviz import models
from h2o_autoviz import visualization


def _group_by_transformation(
    transforms: dict[str, str],
) -> dict[str, list[str]]:
    grouped: dict[str, list[str]] = {}
    for variable, transformation in transforms.items():
        grouped.setdefault(transformation, []).append(variable)
    return grouped


class Autoviz:
    _Section = tuple[str, list[visualization.VegaLiteSpecLike]]
    _CollectResult = tuple[list[_Section], list[Exception]]

    def __init__(self, autoviz_jar_path: str = ""):
        self._autoviz_jar_path = autoviz_jar_path or "libs/autoviz.jar"
        self._processor: Any = None
        self._initialized = False
        self._initialize_jpype()

    def autoviz(
        self,
        data_path: str,
        max_plots: int = defaults.MAX_AUTOVIZ_PLOTS,
    ) -> models.AutoVizResult:
        """Autoviz analyzes the data and automatically provides
        statistically interesting visualizations.

        Args:
            data_path: Path to the data file.
            max_plots: Maximum number of visualizations to be generated.

        Returns:
            Recommended visualizations organized by chart type.
        """
        req = models.VisualizationRequest(
            data_uri=data_path,
            graphic_type="autoviz",
            parameters=models.AutoVizParameters(
                maximum_number_of_plots=max_plots,
            ),
        )
        res = self._make_request(req)
        if "autoviz" not in res:
            raise RuntimeError("Autoviz could not generate visualizations")

        return models.AutoVizResult.from_dict(res["autoviz"])

    def visualize(
        self,
        data_path: str,
        max_plots: int = defaults.MAX_AUTOVIZ_PLOTS,
    ) -> models.VisualizeResult:
        """Generates all statistically interesting visualizations for a dataset.

        Calls the autoviz recommendation engine and then produces each
        recommended chart. Results are returned as a composite Altair
        visualization grouped into sections by chart type.

        Args:
            data_path: Path to the data file.
            max_plots: Maximum number of visualizations per type.

        Returns:
            Composite visualization with sectioned charts and any errors.

        Raises:
            ImportError: If the ``altair`` package is not installed.
        """
        result = self.autoviz(data_path, max_plots)

        sections: list[Autoviz._Section] = []
        errors: list[Exception] = []

        for new_sections, new_errors in [
            self._collect_sections(
                result.histograms,
                "Histograms",
                lambda var: self.histogram(data_path, var),
            ),
            self._collect_sections(
                result.barcharts,
                "Bar Charts",
                lambda var: self.bar_chart(data_path, x_variable_name=var),
            ),
            self._collect_sections(
                result.scatterplots,
                "Scatterplots",
                lambda pair: self.scatterplot(data_path, pair[0], pair[1]),
            ),
            self._collect_sections(
                result.boxplots,
                "Boxplots",
                lambda pair: self.boxplot(data_path, pair[0], pair[1]),
            ),
        ]:
            sections.extend(new_sections)
            errors.extend(new_errors)

        if result.outliers:
            sections.append(("Outliers", list(result.outliers.values())))
        if result.autocorrelations:
            sections.append(
                ("Autocorrelations", list(result.autocorrelations.values()))
            )
        if result.biplot:
            sections.append(("Principal Components Biplot", [result.biplot]))

        if result.transformations:
            for transformation, variables in _group_by_transformation(
                result.transformations.transforms
            ).items():
                new_sections, new_errors = self._collect_sections(
                    {transformation: variables},
                    "Transformations",
                    lambda var, t=transformation: self.histogram(
                        data_path, var, transformation=t
                    ),
                )
                sections.extend(new_sections)
                errors.extend(new_errors)

        chart = visualization.build_visualization(sections)
        return models.VisualizeResult(chart=chart, errors=errors)

    def histogram(
        self,
        data_path: str,
        variable_name: str,
        number_of_bars: int = 0,
        transformation: str = "none",
        mark: str = "bar",
    ) -> models.VegaLiteSpec:
        """Generates a histogram for specific numeric variable.

        Args:
            data_path: Path to the data file.
            variable_name: Name of the variable to be visualized.
            number_of_bars: Number of bars in the histogram.
            transformation: Transformation to be applied to the variable.
            mark: Type of the mark to be used in the visualization. Default is "bar".
                Use "area" to get a density polygon.

        Returns:
            Histogram in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "histogram",
            variable_name=variable_name,
            number_of_bars=number_of_bars,
            transformation=transformation,
            mark=mark,
        )

    def scatterplot(
        self,
        data_path: str,
        x_variable_name: str,
        y_variable_name: str,
        mark: str = "point",
    ) -> models.VegaLiteSpec:
        """Generates a scatterplot for two numeric variables.

        Args:
            data_path: Path to the data file.
            x_variable_name: Name of the variable to be used on the x-axis.
            y_variable_name: Name of the variable to be used on the y-axis.
            mark: Type of the mark to be used in the visualization. Default is "point".
                Use "square" to get square marks.

        Returns:
            Scatterplot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "scatterplot",
            x_variable_name=x_variable_name,
            y_variable_name=y_variable_name,
            mark=mark,
        )

    def bar_chart(
        self,
        data_path: str,
        x_variable_name: str,
        y_variable_name: str = "",
        transpose: bool = False,
        mark: str = "bar",
    ) -> models.VegaLiteSpec:
        """Generates a bar chart for two variables.

        Args:
            data_path: Path to the data file.
            x_variable_name: Name of the variable to be used on the x-axis.
            y_variable_name: Name of the variable to be used on the y-axis.
            transpose: If True, the x and y axes are transposed.
            mark: Type of the mark to be used in the visualization. Default is "bar".
                Use "point" to get a Cleveland dot plot.

        Returns:
            Bar chart in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "bar_chart",
            x_variable_name=x_variable_name,
            y_variable_name=y_variable_name or None,
            transpose=transpose,
            mark=mark,
        )

    def parallel_coordinates_plot(
        self,
        data_path: str,
        variable_names: list[str] | None = None,
        permute: bool = False,
        transpose: bool = False,
        cluster: bool = False,
    ) -> models.VegaLiteSpec:
        """Generates a parallel coordinates plot for two variables.

        Args:
            data_path: Path to the data file.
            variable_names: Name of the variables to be used in the plot.
            permute: If True, use SVD to permute variables.
            transpose: If True, the x and y axes are transposed.
            cluster: If True, visualization will use k-means clustering,
                and color lines by cluster IDs.

        Returns:
            Parallel coordinates plot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "parallel_coordinates_plot",
            variable_names=variable_names,
            permute=permute,
            transpose=transpose,
            cluster=cluster,
        )

    def heatmap(
        self,
        data_path: str,
        variable_names: list[str] | None = None,
        permute: bool = False,
        transpose: bool = False,
        matrix_type: str = "rectangular",
    ) -> models.VegaLiteSpec:
        """Generates a heatmap for two variables.

        Args:
            data_path: Path to the data file.
            variable_names: Name of the variables to be used in the plot.
            permute: If True, use SVD to permute variables.
            transpose: If True, the x and y axes are transposed.
            matrix_type: Type of matrix to be used in the visualization.
                Default is "rectangular". Use "symmetric" to get a symmetric matrix.

        Returns:
            Heatmap in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "heatmap",
            variable_names=variable_names,
            permute=permute,
            transpose=transpose,
            matrix_type=matrix_type,
        )

    def principal_components_plot(
        self,
        data_path: str,
        variable_names: list[str] | None = None,
        cluster: bool = False,
    ) -> models.VegaLiteSpec:
        """Generates a principal components plot for two variables.

        Args:
            data_path: Path to the data file.
            variable_names: Name of the variables to be used in the plot.
            cluster: If True, visualization will use k-means clustering,
                and color plot by cluster IDs.

        Returns:
            Principal components plot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "principal_components_plot",
            variable_names=variable_names,
            cluster=cluster,
        )

    def boxplot(
        self,
        data_path: str,
        variable_name: str,
        group_variable_name: str | None = None,
        transpose: bool = False,
    ) -> models.VegaLiteSpec:
        """Generates a boxplot for two variables.

        Args:
            data_path: Path to the data file.
            variable_name: Name of the variable to be used in the plot.
            group_variable_name: Name of the grouping variable to be used to box.
            transpose: If True, the x and y axes are transposed.

        Returns:
            Boxplot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "boxplot",
            variable_name=variable_name,
            group_variable_name=group_variable_name,
            transpose=transpose,
        )

    def linear_regression(
        self,
        data_path: str,
        x_variable_name: str,
        y_variable_name: str = "counts",
        mark: str = "point",
    ) -> models.VegaLiteSpec:
        """Generates a linear regression plot for two variables.

        Args:
            data_path: Path to the data file.
            x_variable_name: Name of the x variable to be used in the plot.
            y_variable_name: Name of the y variable to be used in the plot.
            mark: Type of mark to be used in the plot. Default is "point".
                Use "square" to get a square mark.

        Returns:
            Linear regression plot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "linear_regression",
            x_variable_name=x_variable_name,
            y_variable_name=y_variable_name,
            mark=mark,
        )

    def loess_regression(
        self,
        data_path: str,
        x_variable_name: str,
        y_variable_name: str = "counts",
        mark: str = "point",
        bandwidth: float = 0.5,
    ) -> models.VegaLiteSpec:
        """Generates a loess regression plot for two variables.

        Args:
            data_path: Path to the data file.
            x_variable_name: Name of the x variable to be used in the plot.
            y_variable_name: Name of the y variable to be used in the plot.
            mark: Type of mark to be used in the plot. Default is "point".
                Use "square" to get a square mark.
            bandwidth: Number in the (0,1) interval denoting proportion of cases in
                smoothing window. Default is 0.5.

        Returns:
            Loess regression plot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "loess_regression",
            x_variable_name=x_variable_name,
            y_variable_name=y_variable_name,
            mark=mark,
            bandwidth=bandwidth,
        )

    def dotplot(
        self,
        data_path: str,
        variable_name: str,
        mark: str = "point",
    ) -> models.VegaLiteSpec:
        """Generates a dotplot for a variable.

        Args:
            data_path: Path to the data file.
            variable_name: Name of the variable to be used in the plot.
            mark: Type of mark to be used in the plot. Default is "point".
                Use "square" to get a square mark.

        Returns:
            Dotplot in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "dotplot",
            variable_name=variable_name,
            mark=mark,
        )

    def distribution_plot(
        self,
        data_path: str,
        x_variable_name: str,
        y_variable_name: str = "",
        subtype: str = "probability_plot",
        distribution: str = "normal",
        mark: str = "point",
        transpose: bool = False,
    ) -> models.VegaLiteSpec:
        """Generates a distribution plot for a variable.

        Args:
            data_path: Path to the data file.
            x_variable_name: Name of the x variable to be used in the plot.
            y_variable_name: Name of the y variable to be used in the plot.
            subtype: Type of distribution plot to be generated.
                Default is "probability_plot". Use "quantile_plot" to get a
                quantile plot.
            distribution: Type of distribution to be used in the plot.
                Default is "normal". Use "uniform" to get a uniform distribution.
            mark: Type of mark to be used in the plot. Default is "point".
                Use "square" to get a square mark.
            transpose: Transpose the plot. Default is False.

        Returns:
            Distribution plot in Vega-Lite format.
        """
        if subtype == "quantile_plot" and not y_variable_name:
            raise ValueError("y_variable_name must be specified for quantile plot")

        return self._request_spec(
            data_path,
            "distribution_plot",
            x_variable_name=x_variable_name,
            y_variable_name=y_variable_name or None,
            subtype=subtype,
            distribution=distribution,
            mark=mark,
            transpose=transpose,
        )

    def pie_chart(
        self,
        data_path: str,
        variable_name: str,
    ) -> models.VegaLiteSpec:
        """Generates a pie chart for a variable.

        Args:
            data_path: Path to the data file.
            variable_name: Name of the variable to be used in the plot.

        Returns:
            Pie chart in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "pie_chart",
            variable_name=variable_name,
        )

    def scatterplot_matrix(
        self,
        data_path: str,
        variable_names: list[str] | None = None,
        cluster: bool = False,
    ) -> models.VegaLiteSpec:
        """Generates a scatterplot matrix for a set of variables.

        Args:
            data_path: Path to the data file.
            variable_names: Names of the variables to be used in the plot.
                If no variables are specified, all variables in the dataset
                will be used.
            cluster: K-means cluster variables and color plot by cluster IDs.
                Default is False.

        Returns:
            Scatterplot matrix in Vega-Lite format.
        """
        return self._request_spec(
            data_path,
            "scatterplot_matrix",
            variable_names=variable_names,
            cluster=cluster,
        )

    def autocorrelation_plot(
        self,
        data_path: str,
        x_variable_name: str,
        y_variable_name: str = "",
        subtype: str = "acf",
    ) -> models.VegaLiteSpec:
        """Generates an autocorrelation plot for a variable.

        Note, that all variables need to be continuous.

        Args:
            data_path: Path to the data file.
            x_variable_name: Name of the x variable to be used in the plot.
            y_variable_name: Name of the y variable to be used in the plot.
            subtype: Type of autocorrelation plot to be generated. Default is "acf",
                which will plot the values of the autocorrelation function.
                Use "pacf" to plot the partial autocorrelation function.
                Use "ccf" to plot the cross-correlation function.

        Returns:
            Autocorrelation plot in Vega-Lite format.
        """
        if subtype == "ccf" and not y_variable_name:
            raise ValueError(
                "y_variable_name must be specified for cross-correlation plot"
            )

        return self._request_spec(
            data_path,
            "autocorrelation_plot",
            x_variable_name=x_variable_name,
            y_variable_name=y_variable_name or None,
            subtype=subtype,
        )

    def _request_spec(
        self,
        data_path: str,
        graphic_type: str,
        **params: Any,
    ) -> models.VegaLiteSpec:
        req = models.VisualizationRequest(
            data_uri=data_path,
            graphic_type=graphic_type,
            parameters=models.VisualizationParameters(**params),
        )
        res = self._make_request(req)
        if graphic_type not in res:
            raise RuntimeError(
                f"{graphic_type.replace('_', ' ')} could not be generated"
            )
        return models.VegaLiteSpec.from_dict(res[graphic_type])

    def _collect_sections(
        self,
        categories: dict[str, list],
        title_template: str,
        make_spec: Callable[..., models.VegaLiteSpec],
    ) -> _CollectResult:
        sections: list[Autoviz._Section] = []
        errors: list[Exception] = []
        for category, items in categories.items():
            specs: list[models.VegaLiteSpec] = []
            for item in items:
                try:
                    specs.append(make_spec(item))
                except Exception as exc:
                    errors.append(exc)
            if specs:
                sections.append((f"{title_template} — {category}", specs))
        return sections, errors

    def _initialize_jpype(self):
        if self._initialized:
            return

        if not os.path.exists(self._autoviz_jar_path):
            raise FileNotFoundError(
                f"Autoviz jar file was not found at {self._autoviz_jar_path}"
            )

        try:
            jpype.startJVM(classpath=[self._autoviz_jar_path])
        except OSError as exc:
            if str(exc) == "JVM is already started":
                # JVM is not reinitialized and should work as excpected
                self._initialized = True
                return
            raise

        self._initialized = True

    def _make_request(self, req: models.VisualizationRequest) -> dict:
        """Makes a request to the Autoviz Java library."""
        self._import_processor()
        try:
            res_json = self._processor.getGraphics(json.dumps(req.to_dict()))
        except Exception as exc:
            if "FileNotFound" in str(exc):
                raise FileNotFoundError("Data file was not found") from exc

            raise RuntimeError("Autoviz failed processing the visualization") from exc

        res = json.loads(str(res_json))
        return res

    def _import_processor(self):
        if not self._initialized:
            raise RuntimeError("Autoviz Java library was not successfully initialized")

        if self._processor is not None:
            return

        try:
            # NOTE: This import style is preferred by JPype
            # ref https://jpype.readthedocs.io/en/latest/imports.html
            from com.h2o import Processor  # ty: ignore[unresolved-import]
        except ModuleNotFoundError as exc:
            raise RuntimeError("Autoviz jar file was not found") from exc

        self._processor = Processor
