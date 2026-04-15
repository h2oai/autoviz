import pytest

import h2o_autoviz


def test_initializtion():
    # Arrange

    # Act
    res = h2o_autoviz.Autoviz()

    # Assert
    assert res._initialized is True


def test_deplicate_initializtion():
    # Arrange
    h2o_autoviz.Autoviz()

    # Act & Assert no error
    h2o_autoviz.Autoviz()


def test_histogram():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/credit_card.csv"
    autoviz = h2o_autoviz.Autoviz()
    expected = {
        "schema": "https://vega.github.io/schema/vega-lite/v3.json",
        "data": {
            "values": [
                {"bin_start": 20.0, "count": 2685.0, "bin_end": 24.0},
                {"bin_start": 24.0, "count": 5328.0, "bin_end": 28.0},
                {"bin_start": 28.0, "count": 5375.0, "bin_end": 32.0},
                {"bin_start": 32.0, "count": 4529.0, "bin_end": 36.0},
                {"bin_start": 36.0, "count": 3809.0, "bin_end": 40.0},
                {"bin_start": 40.0, "count": 2988.0, "bin_end": 44.0},
                {"bin_start": 44.0, "count": 2154.0, "bin_end": 48.0},
                {"bin_start": 48.0, "count": 1507.0, "bin_end": 52.0},
                {"bin_start": 52.0, "count": 959.0, "bin_end": 56.0},
                {"bin_start": 56.0, "count": 394.0, "bin_end": 60.0},
                {"bin_start": 60.0, "count": 162.0, "bin_end": 64.0},
                {"bin_start": 64.0, "count": 70.0, "bin_end": 68.0},
                {"bin_start": 68.0, "count": 31.0, "bin_end": 72.0},
                {"bin_start": 72.0, "count": 8.0, "bin_end": 76.0},
                {"bin_start": 76.0, "count": 1.0, "bin_end": 80.0},
            ]
        },
        "mark": {"type": "bar"},
        "encoding": {
            "x": {
                "field": "bin_start",
                "bin": {"binned": True, "step": 4.0},
                "type": "quantitative",
                "axis": {"title": "AGE"},
            },
            "y": {"field": "count", "type": "quantitative"},
            "x2": {"field": "bin_end"},
        },
    }

    # Act
    res = autoviz.histogram(data, "AGE")

    # Assert
    assert res.schema == expected["schema"]
    assert res.data == expected["data"]
    assert res.mark == expected["mark"]
    assert res.encoding == expected["encoding"]


def test_scatterplot():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.scatterplot(data, "hours_per_week", "age")

    # Assert
    assert res is not None
    assert res.data is not None


@pytest.mark.parametrize(
    "x_variable_name, mark",
    [
        ("occupation$", "bar"),
        ("occupation$", "area"),
        ("occupation$", "point"),
    ],
)
def test_bar_charts(x_variable_name, mark):
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.bar_chart(
        data_path=data,
        x_variable_name=x_variable_name,
        mark=mark,
    )

    # Assert
    assert res is not None
    assert res.data is not None


def test_parallel_coordinates_plot():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/wine.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.parallel_coordinates_plot(
        data_path=data,
        transpose=False,
        permute=True,
        cluster=True,
    )

    # Assert
    assert res is not None
    assert res.data is not None


@pytest.mark.parametrize(
    "matrix_type, permute, transpose",
    [
        ("rectangular", True, False),
        ("symmetric", False, False),
        ("symmetric", True, False),
    ],
)
def test_heatmap(matrix_type, permute, transpose):
    # Arrange
    data = "../library/src/test/java/com/h2o/data/crimeData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.heatmap(
        data_path=data,
        matrix_type=matrix_type,
        permute=permute,
        transpose=transpose,
    )

    # Assert
    assert res is not None
    assert res.data is not None


def test_heatmap_show():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/crimeData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.heatmap(
        data,
        matrix_type="symmetric",
        permute=True,
    ).show()

    # Assert
    assert res is not None


def test_principal_components_plot():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/credit_card.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.principal_components_plot(
        data_path=data,
        cluster=True,
    )

    # Assert
    assert res is not None
    assert res.data is not None


def test_boxplot():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.boxplot(data, "hours_per_week", "occupation$", True)

    # Assert
    assert res is not None
    assert res.data is not None


def test_linear_regression():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.linear_regression(data, "hours_per_week", "age")

    # Assert
    assert res is not None
    assert res.data is not None


def test_loess_regression():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.loess_regression(data, "hours_per_week", "age", bandwidth=0.3)

    # Assert
    assert res is not None
    assert res.data is not None


def test_dotplot():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.dotplot(data, "hours_per_week")

    # Assert
    assert res is not None
    assert res.data is not None


@pytest.mark.parametrize(
    "subtype, x_variable_name, distribution",
    [
        ("probability_plot", "ORIGINAL_COMBINED_LOAN_TO_VALUE", "normal"),
        ("probability_plot", "ORIGINAL_COMBINED_LOAN_TO_VALUE", "uniform"),
    ],
)
def test_distribution_plot(subtype, x_variable_name, distribution):
    # Arrange
    data = "../library/src/test/java/com/h2o/scripts/testJSON.json"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.distribution_plot(
        data_path=data,
        subtype=subtype,
        x_variable_name=x_variable_name,
        distribution=distribution,
    )

    # Assert
    assert res is not None
    assert res.data is not None


def test_quantile_plot_fails_without_y():
    # Arrange
    data = "../library/src/test/java/com/h2o/scripts/testJSON.json"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    with pytest.raises(ValueError) as exc:
        autoviz.distribution_plot(
            data_path=data,
            subtype="quantile_plot",
            x_variable_name="ORIGINAL_COMBINED_LOAN_TO_VALUE",
        )

    # Assert
    assert "y_variable_name must be specified" in str(exc.value)


def test_pie_chart():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/adultData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.pie_chart(data, "occupation$")

    # Assert
    assert res is not None
    assert res.data is not None


def test_scatterplot_matrix():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/crimeData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.scatterplot_matrix(data)

    # Assert
    assert res is not None
    assert res.repeat is not None


@pytest.mark.parametrize(
    "subtype, x_variable_name, y_variable_name",
    [
        ("acf", "x", None),
        ("pacf", "x", None),
        ("ccf", "x", "zero"),
    ],
)
def test_autocorrelation_plot(subtype, x_variable_name, y_variable_name):
    # Arrange
    data = "../library/src/test/java/com/h2o/data/nastyData.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.autocorrelation_plot(
        data_path=data,
        subtype=subtype,
        x_variable_name=x_variable_name,
        y_variable_name=y_variable_name,
    )

    # Assert
    assert res is not None
    assert res.data is not None


def test_autoviz():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/clusters.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.autoviz(data)

    # Assert
    assert res is not None
    assert res.histograms
    assert res.scatterplots


def test_autoviz_with_max_plots():
    # Arrange
    data = "../library/src/test/java/com/h2o/data/clusters.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    res = autoviz.autoviz(data, max_plots=2)

    # Assert
    assert res is not None
    assert res.histograms


def test_autoviz_non_existing_file():
    # Arrange
    data = "non_existing_file.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act & Assert
    with pytest.raises(FileNotFoundError):
        autoviz.autoviz(data)


def test_non_existing_file():
    # Arrange
    data = "non_existing_file.csv"
    autoviz = h2o_autoviz.Autoviz()

    # Act
    with pytest.raises(FileNotFoundError) as exc:
        autoviz._make_request(
            req=h2o_autoviz.VisualizationRequest(
                data_uri=data,
                graphic_type="autoviz",
                parameters=h2o_autoviz.VisualizationParameters(),
            )
        )

    # Assert
    assert "Data file was not found" in str(exc.value)
