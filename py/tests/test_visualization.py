import json

import altair
import pytest

import h2o_autoviz
from h2o_autoviz import autoviz as autoviz_module
from h2o_autoviz import visualization

SAMPLE_SPEC_DICT = {
    "$schema": "https://vega.github.io/schema/vega-lite/v3.json",
    "data": {"values": [{"x": 1, "y": 2}, {"x": 3, "y": 4}]},
    "mark": "point",
    "encoding": {
        "x": {"field": "x", "type": "quantitative"},
        "y": {"field": "y", "type": "quantitative"},
    },
}

LAYERED_SPEC_DICT = {
    "$schema": "https://vega.github.io/schema/vega-lite/v3.json",
    "data": {"values": [{"x": 1, "y": 2}]},
    "layer": [
        {
            "mark": "point",
            "encoding": {
                "x": {"field": "x", "type": "quantitative"},
                "y": {"field": "y", "type": "quantitative"},
            },
        },
        {
            "mark": "line",
            "encoding": {
                "x": {"field": "x", "type": "quantitative"},
                "y": {"field": "y", "type": "quantitative"},
            },
        },
    ],
}

REPEATED_SPEC_DICT = {
    "$schema": "https://vega.github.io/schema/vega-lite/v3.json",
    "data": {"values": [{"x": 1, "y": 2}]},
    "repeat": {"row": ["x"], "column": ["y"]},
    "spec": {
        "mark": "point",
        "encoding": {
            "x": {"field": {"repeat": "column"}, "type": "quantitative"},
            "y": {"field": {"repeat": "row"}, "type": "quantitative"},
        },
    },
}


def test_to_chart_returns_altair_chart():
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)

    # Act
    chart = spec.to_chart()

    # Assert
    assert isinstance(chart, altair.Chart)


def test_to_chart_preserves_encoding():
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)

    # Act
    chart = spec.to_chart()

    # Assert
    chart_dict = chart.to_dict()
    assert chart_dict["encoding"]["x"]["field"] == "x"
    assert chart_dict["encoding"]["y"]["field"] == "y"


def test_to_chart_layered_spec():
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(LAYERED_SPEC_DICT)

    # Act
    chart = spec.to_chart()

    # Assert
    chart_dict = chart.to_dict(validate=False)
    assert "layer" in chart_dict


def test_to_chart_repeated_spec():
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(REPEATED_SPEC_DICT)

    # Act
    chart = spec.to_chart()

    # Assert
    chart_dict = chart.to_dict(validate=False)
    assert "repeat" in chart_dict


def test_to_dict_excludes_metadata_fields():
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(
        {
            **SAMPLE_SPEC_DICT,
            "variable_names": ["x", "y"],
            "row_indices": [["1", "2"]],
        }
    )

    # Act
    result = spec.to_dict()

    # Assert
    assert "variable_names" not in result
    assert "row_indices" not in result
    assert spec.variable_names == ["x", "y"]


def _make_spec():
    return h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)


@pytest.mark.parametrize(
    "transforms, expected",
    [
        (
            {"age": "log", "income": "square_root", "balance": "log"},
            {"log": ["age", "balance"], "square_root": ["income"]},
        ),
        ({}, {}),
        ({"x": "inverse"}, {"inverse": ["x"]}),
    ],
)
def test_group_by_transformation(transforms, expected):
    # Arrange & Act
    result = autoviz_module._group_by_transformation(transforms)

    # Assert
    assert result == expected


def test_build_visualization_empty_sections():
    # Arrange & Act
    result = visualization.build_visualization([])

    # Assert
    assert result is None


@pytest.mark.parametrize(
    "sections",
    [
        [("Histograms", [_make_spec(), _make_spec()])],
        [("Histograms", [_make_spec()]), ("Scatterplots", [_make_spec()])],
    ],
)
def test_build_visualization(sections):
    # Arrange & Act
    result = visualization.build_visualization(sections)

    # Assert
    assert isinstance(result, altair.VConcatChart)


def test_visualize_result_show_returns_chart():
    # Arrange
    chart = visualization.build_visualization([("Test", [_make_spec()])])
    result = h2o_autoviz.VisualizeResult(chart=chart)

    # Act & Assert
    assert result.show() is chart


def test_visualize_result_repr_mimebundle_without_chart():
    # Arrange
    result = h2o_autoviz.VisualizeResult()

    # Act
    bundle = result._repr_mimebundle_()

    # Assert
    assert bundle == {"text/plain": "No visualizations were generated."}


def test_visualize_result_repr_mimebundle_with_chart():
    # Arrange
    chart = visualization.build_visualization([("Test", [_make_spec()])])
    result = h2o_autoviz.VisualizeResult(chart=chart)

    # Act
    bundle = result._repr_mimebundle_()

    # Assert
    assert bundle is not None
    assert len(bundle) > 0


def test_infer_format_from_extension():
    # Arrange & Act & Assert
    assert visualization.infer_format("chart.json") == "json"
    assert visualization.infer_format("chart.HTML") == "html"
    assert visualization.infer_format("/tmp/out.png") == "png"


def test_infer_format_no_extension_raises():
    # Arrange & Act & Assert
    with pytest.raises(ValueError, match="Cannot infer format"):
        visualization.infer_format("chart_without_ext")


def test_vegalite_spec_save_json(tmp_path):
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)
    path = str(tmp_path / "chart.json")

    # Act
    spec.save(path)

    # Assert
    parsed = json.loads((tmp_path / "chart.json").read_text())
    assert parsed["mark"] == "point"


def test_vegalite_spec_save_html(tmp_path):
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)
    path = str(tmp_path / "chart.html")

    # Act
    spec.save(path)

    # Assert
    assert len((tmp_path / "chart.html").read_text()) > 0


def test_vegalite_spec_save_explicit_format(tmp_path):
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)
    path = str(tmp_path / "chart_no_ext")

    # Act
    spec.save(path, fmt="json")

    # Assert
    parsed = json.loads((tmp_path / "chart_no_ext").read_text())
    assert parsed["mark"] == "point"


def test_vegalite_spec_save_unsupported_format(tmp_path):
    # Arrange
    spec = h2o_autoviz.VegaLiteSpec.from_dict(SAMPLE_SPEC_DICT)

    # Act & Assert
    with pytest.raises(ValueError, match="Unsupported format"):
        spec.save(str(tmp_path / "chart.bmp"))


@pytest.mark.parametrize("fmt", ["json", "html"])
def test_visualize_result_save(tmp_path, fmt):
    # Arrange
    chart = visualization.build_visualization([("Test", [_make_spec()])])
    result = h2o_autoviz.VisualizeResult(chart=chart)
    path = str(tmp_path / f"chart.{fmt}")

    # Act
    result.save(path)

    # Assert
    assert (tmp_path / f"chart.{fmt}").read_text()


def test_visualize_result_save_no_chart_raises():
    # Arrange
    result = h2o_autoviz.VisualizeResult()

    # Act & Assert
    with pytest.raises(ValueError, match="No visualizations to save"):
        result.save("chart.json")


@pytest.mark.parametrize(
    "data_path",
    [
        "../library/src/test/java/com/h2o/data/adultData.csv",
        "../library/src/test/java/com/h2o/data/clusters.csv",
        "../library/src/test/java/com/h2o/data/iris.csv",
        "../library/src/test/java/com/h2o/data/wine.csv",
    ],
)
def test_visualize(data_path):
    # Arrange
    viz = h2o_autoviz.Autoviz()

    # Act
    result = viz.visualize(data_path)

    # Assert
    assert isinstance(result, h2o_autoviz.VisualizeResult)
    assert result.chart is not None
