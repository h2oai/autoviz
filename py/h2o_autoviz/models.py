# Copyright 2017-2026 H2O.ai, Inc. All rights reserved.
"""Typed dataclass definitions for Autoviz visualization requests and responses.

These structures mirror the Java classes in the Autoviz library
and provide typed alternatives to working with raw dicts.
"""

from __future__ import annotations

import dataclasses
from typing import Any
from typing import ClassVar

from h2o_autoviz import defaults
from h2o_autoviz import visualization


@dataclasses.dataclass
class AutoVizParameters:
    """Parameters for the autoviz recommendation endpoint.

    Attributes:
        json_dialect: Output format dialect. Only ``"Vega"`` is currently supported.
        maximum_number_of_plots: Maximum number of plots per type in autoviz.
    """

    json_dialect: str = defaults.DEFAULT_SCHEMA
    maximum_number_of_plots: int = defaults.MAX_AUTOVIZ_PLOTS

    def to_dict(self) -> dict[str, Any]:
        """Convert to a dict."""
        return {f.name: getattr(self, f.name) for f in dataclasses.fields(self)}


@dataclasses.dataclass
class VisualizationParameters:
    """Parameters for individual visualization requests.

    Mirrors the Java ``com.h2o.Parameters`` class. Each visualization type
    uses a different subset of these fields — only explicitly set fields
    are included in the request.

    Attributes:
        json_dialect: Output format dialect. Only ``"Vega"`` is currently supported.
        variable_name: Target variable (histogram, dotplot, pie_chart, boxplot).
        variable_names: Target variables (parallel_coordinates, heatmap,
            principal_components, scatterplot_matrix).
        x_variable_name: X-axis variable (scatterplot, bar_chart, regressions,
            distribution_plot, autocorrelation_plot).
        y_variable_name: Y-axis variable (scatterplot, bar_chart, regressions,
            distribution_plot, autocorrelation_plot).
        group_variable_name: Grouping variable for boxplot.
        mark: Mark type (e.g. ``"bar"``, ``"point"``, ``"area"``).
        number_of_bars: Number of bars for histogram.
        transformation: Variable transformation (``"none"``, ``"square_root"``,
            ``"log"``, ``"inverse"``).
        bandwidth: Bandwidth for loess smoother, in the (0, 1) interval.
        subtype: Visualization subtype (e.g. ``"acf"``, ``"probability_plot"``).
        distribution: Distribution for probability plots
            (``"normal"``, ``"uniform"``).
        matrix_type: Heatmap matrix type (``"rectangular"``, ``"symmetric"``).
        permute: If True, use SVD to permute variables.
        transpose: If True, transpose x and y axes.
        cluster: If True, apply k-means clustering and color by cluster ID.
    """

    json_dialect: str = defaults.DEFAULT_SCHEMA
    variable_name: str | None = None
    variable_names: list[str] | None = None
    x_variable_name: str | None = None
    y_variable_name: str | None = None
    group_variable_name: str | None = None
    mark: str | None = None
    number_of_bars: int | None = None
    transformation: str | None = None
    bandwidth: float | None = None
    subtype: str | None = None
    distribution: str | None = None
    matrix_type: str | None = None
    permute: bool | None = None
    transpose: bool | None = None
    cluster: bool | None = None

    def to_dict(self) -> dict[str, Any]:
        """Convert to a dict, omitting ``None`` values."""
        return {
            f.name: v
            for f in dataclasses.fields(self)
            if (v := getattr(self, f.name)) is not None
        }


@dataclasses.dataclass
class VisualizationRequest:
    """Request to generate a visualization.

    Mirrors the Java ``Request`` / ``Graphic1`` / ``Data1`` structure
    used by ``com.h2o.Processor.getGraphics``.

    Attributes:
        data_uri: Path to the data file.
        graphic_type: Visualization type identifier
            (e.g. ``"histogram"``, ``"autoviz"``).
        parameters: Request parameters.
    """

    data_uri: str
    graphic_type: str
    parameters: AutoVizParameters | VisualizationParameters

    def to_dict(self) -> dict[str, Any]:
        """Convert to the nested dict expected by the Java processor."""
        return {
            "data": {"uri": self.data_uri},
            "graphic": {
                "type": self.graphic_type,
                "parameters": self.parameters.to_dict(),
            },
        }


@dataclasses.dataclass
class VegaLiteSpec:
    """A Vega-Lite visualization specification.

    Generic representation of a Vega-Lite JSON spec returned by individual
    visualization endpoints (histogram, scatterplot, bar_chart, etc.).
    The spec can be passed directly to Vega-Lite compatible renderers
    such as Altair via ``alt.Chart.from_dict(spec.to_dict())``.

    Attributes:
        schema: Vega-Lite schema URL.
        data: Data values embedded in the spec, typically ``{"values": [...]}``.
        mark: Mark type (e.g. ``"bar"``, ``"point"``) or mark definition object.
        encoding: Channel encodings mapping visual properties to data fields.
        layer: Layer specifications for layered charts (e.g. regression overlays).
        title: Chart title.
        width: Chart width in pixels.
        height: Chart height in pixels.
        config: Vega-Lite configuration overrides.
        projection: Geographic projection settings
            (used by pie chart implementation).
        repeat: Repeat mapping for faceted charts (e.g. scatterplot matrix).
        spec: Unit spec used inside repeat/facet compositions.
        scale: Scale overrides.
        variable_names: Variable names included in the visualization
            (principal components).
        row_indices: Row indices of detected outliers.
    """

    schema: str | None = None
    data: dict[str, Any] | None = None
    mark: str | dict[str, Any] | None = None
    encoding: dict[str, Any] | None = None
    layer: list[dict[str, Any]] | None = None
    title: str | None = None
    width: int | None = None
    height: int | None = None
    config: dict[str, Any] | None = None
    projection: dict[str, Any] | None = None
    repeat: dict[str, list[str]] | None = None
    spec: dict[str, Any] | None = None
    scale: dict[str, Any] | None = None
    variable_names: list[str] | None = None
    row_indices: list[list[str]] | None = None

    @classmethod
    def from_dict(cls, data: dict[str, Any]) -> VegaLiteSpec:
        """Create a VegaLiteSpec from a raw dictionary.

        Args:
            data: Raw Vega-Lite JSON parsed as a Python dict.

        Returns:
            Typed visualization specification.
        """
        field_names = {f.name for f in dataclasses.fields(cls)}
        normalized = {("schema" if k == "$schema" else k): v for k, v in data.items()}
        known = {k: v for k, v in normalized.items() if k in field_names}
        return cls(**known)

    _METADATA_FIELDS: ClassVar[set[str]] = {"variable_names", "row_indices"}

    def to_dict(self) -> dict[str, Any]:
        """Convert to a plain dictionary suitable for Vega-Lite renderers.

        Returns:
            Vega-Lite spec as a dictionary with ``None`` values omitted,
            ``schema`` mapped to the standard ``$schema`` key, and
            autoviz metadata fields excluded.
        """
        result: dict[str, Any] = {}
        for field in dataclasses.fields(self):
            if field.name in self._METADATA_FIELDS:
                continue
            value = getattr(self, field.name)
            if value is None:
                continue
            key = "$schema" if field.name == "schema" else field.name
            result[key] = value
        return result

    def to_chart(self) -> Any:
        """Convert to an Altair chart object.

        Returns:
            An ``altair.Chart`` (or layered/repeated chart) that can be
            displayed in Jupyter or saved to file.

        Raises:
            ImportError: If the ``altair`` package is not installed.
        """
        return visualization.spec_to_chart(self.to_dict())

    def save(self, path: str, fmt: str | None = None) -> None:
        """Save the visualization to a file.

        Supported formats: ``json``, ``html``, ``png``, ``svg``, ``pdf``.
        The format is inferred from the file extension when not specified.

        PNG, SVG, and PDF require the ``vl-convert-python`` package.
        Install with: ``pip install h2o_autoviz[export]``

        Args:
            path: Output file path.
            fmt: Output format. Inferred from *path* extension when ``None``.

        Raises:
            ImportError: If ``altair`` is not installed, or if
                ``vl-convert-python`` is needed but missing.
            ValueError: If the format cannot be inferred or is not supported.
        """
        visualization.save_chart(self.to_chart(), path, fmt)

    def show(self) -> visualization.VegaLiteRenderable:
        """Display the visualization in a Jupyter notebook.

        Returns a renderable object. Jupyter renders it automatically
        when it is the last expression in a cell.

        Returns:
            A renderable Vega-Lite visualization.
        """
        return visualization.VegaLiteRenderable(self.to_dict())


@dataclasses.dataclass
class VisualizeResult:
    """Result of the ``visualize()`` method.

    Contains sectioned Altair charts composed into a single visualization
    and a list of errors encountered while generating individual charts.

    Attributes:
        chart: Composite Altair chart with all recommended visualizations,
            or ``None`` if no charts could be generated.
        errors: Exceptions from individual chart generation failures,
            with full tracebacks preserved.
    """

    chart: Any = None
    errors: list[Exception] = dataclasses.field(default_factory=list)

    def save(self, path: str, fmt: str | None = None) -> None:
        """Save the composite visualization to a file.

        Supported formats: ``json``, ``html``, ``png``, ``svg``, ``pdf``.
        The format is inferred from the file extension when not specified.

        PNG, SVG, and PDF require the ``vl-convert-python`` package.
        Install with: ``pip install h2o_autoviz[export]``

        Args:
            path: Output file path.
            fmt: Output format. Inferred from *path* extension when ``None``.

        Raises:
            ValueError: If no visualizations were generated, or if the
                format cannot be inferred or is not supported.
            ImportError: If ``vl-convert-python`` is needed but missing.
        """
        if self.chart is None:
            raise ValueError("No visualizations to save")
        visualization.save_chart(self.chart, path, fmt)

    def show(self) -> Any:
        """Display the composite visualization in a Jupyter notebook.

        Returns:
            The composite Altair chart, which Jupyter renders automatically
            when it is the last expression in a cell.
        """
        return self.chart

    def _repr_mimebundle_(self, **kwargs: Any) -> dict[str, Any]:
        if self.chart is not None:
            return self.chart._repr_mimebundle_(**kwargs)
        return visualization.VegaLiteRenderable(None)._repr_mimebundle_(**kwargs)


@dataclasses.dataclass
class TransformationsResult:
    """Recommended variable transformations identified by autoviz analysis.

    Attributes:
        transforms: Mapping of variable names to their recommended transformations.
    """

    transforms: dict[str, str] = dataclasses.field(default_factory=dict)

    @classmethod
    def from_dict(cls, data: dict[str, Any]) -> TransformationsResult:
        return cls(transforms=data.get("transforms", {}))


@dataclasses.dataclass
class AutoVizResult:
    """Result of automatic visualization recommendation.

    Returned by the ``Autoviz.autoviz()`` endpoint. Contains recommended
    visualizations organized by chart type, along with detected outliers,
    autocorrelations, recommended transformations, and a principal
    components biplot.

    Attributes:
        scatterplots: Recommended scatterplots. Keys are category labels, values are
            lists of variable name pairs ``[x_var, y_var]``.
        barcharts: Recommended bar charts. Keys are category labels, values are
            lists of variable names.
        histograms: Recommended histograms. Keys are category labels, values are
            lists of variable names.
        boxplots: Recommended boxplots. Keys are category labels, values are
            lists of variable name pairs ``[var, group_var]``.
        outliers: Detected outlier visualizations as Vega-Lite specs keyed by
            variable name.
        autocorrelations: Autocorrelation visualizations as Vega-Lite specs keyed by
            variable name.
        transformations: Recommended variable transformations.
        biplot: Principal components biplot visualization.
    """

    scatterplots: dict[str, list[list[str]]] = dataclasses.field(default_factory=dict)
    barcharts: dict[str, list[str]] = dataclasses.field(default_factory=dict)
    histograms: dict[str, list[str]] = dataclasses.field(default_factory=dict)
    boxplots: dict[str, list[list[str]]] = dataclasses.field(default_factory=dict)
    outliers: dict[str, VegaLiteSpec] = dataclasses.field(default_factory=dict)
    autocorrelations: dict[str, VegaLiteSpec] = dataclasses.field(default_factory=dict)
    transformations: TransformationsResult | None = None
    biplot: VegaLiteSpec | None = None

    @classmethod
    def from_dict(cls, data: dict[str, Any]) -> AutoVizResult:
        """Create an AutoVizResult from a raw dictionary.

        Args:
            data: Raw autoviz response parsed as a Python dict.

        Returns:
            Typed autoviz result.
        """
        outliers = {
            k: VegaLiteSpec.from_dict(v) for k, v in data.get("outliers", {}).items()
        }
        autocorrelations = {
            k: VegaLiteSpec.from_dict(v)
            for k, v in data.get("autocorrelations", {}).items()
        }

        transformations_raw = data.get("transformations")
        transformations = (
            TransformationsResult.from_dict(transformations_raw)
            if transformations_raw
            else None
        )

        biplot_raw = data.get("biplot")
        biplot = VegaLiteSpec.from_dict(biplot_raw) if biplot_raw else None

        return cls(
            scatterplots=data.get("scatterplots", {}),
            barcharts=data.get("barcharts", {}),
            histograms=data.get("histograms", {}),
            boxplots=data.get("boxplots", {}),
            outliers=outliers,
            autocorrelations=autocorrelations,
            transformations=transformations,
            biplot=biplot,
        )
