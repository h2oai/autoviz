<p align="center">
  <h1 align="center">Autoviz</h1>
  <p align="center">
    <em>Automatic visualization of datasets by Leland Wilkinson</em>
  </p>
</p>

<p align="center">
  <a href="https://github.com/h2oai/autoviz/actions/workflows/pipeline.yaml"><img src="https://github.com/h2oai/autoviz/actions/workflows/pipeline.yaml/badge.svg" alt="CI Pipeline"></a>
  <a href="https://github.com/h2oai/autoviz/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-blue.svg" alt="License"></a>
  <a href="https://pypi.org/project/h2o-autoviz/"><img src="https://img.shields.io/pypi/v/h2o-autoviz.svg" alt="PyPI"></a>
  <a href="https://www.python.org/downloads/"><img src="https://img.shields.io/badge/python-3.11%2B-blue.svg" alt="Python 3.11+"></a>
  <a href="https://adoptium.net/"><img src="https://img.shields.io/badge/java-21-orange.svg" alt="Java 21"></a>
  <a href="https://github.com/h2oai/autoviz/issues"><img src="https://img.shields.io/github/issues/h2oai/autoviz.svg" alt="GitHub Issues"></a>
</p>

---

Autoviz is an **automatic visualization system** that analyzes datasets and intelligently selects, ranks, and generates the most statistically interesting visualizations. Unlike automated charting tools where the user decides what to show, Autoviz examines the statistical properties of your data and decides *what* to visualize and *how* to display it.

Originally created by [Leland Wilkinson](https://en.wikipedia.org/wiki/Leland_Wilkinson) -- author of [*The Grammar of Graphics*](https://link.springer.com/book/10.1007/0-387-28695-0), creator of SYSTAT, and former Chief Scientist at H2O.ai -- Autoviz is designed to give you an expert-level first glance at your data before modeling, surfacing anomalies, outliers, and data quality issues that could jeopardize model validity.

<p align="center">
  <img src="examples/visualization.png" alt="Autoviz example output" width="800">
  <br>
</p>

## Highlights

- **Intelligent visualization selection** -- automatically examines all feature pairs and statistical properties to recommend the most relevant charts
- **Outlier detection** -- flags anomalous values using algorithms based on [Wilkinson (2018)](https://pubmed.ncbi.nlm.nih.gov/28866555/)
- **Data transformation recommendations** -- suggests log, square root, inverse, and Yeo-Johnson transformations using the Tukey ladder of powers
- **Data quality analysis** -- detects spikes, gaps, skewness, heteroscedasticity, missing value patterns, constants, and duplicate columns
- **20+ visualization types** -- from histograms and scatterplots to biplots, radar plots, and correlation networks
- **Vega-Lite output** -- all visualizations are produced as Vega-Lite JSON specs, renderable in Jupyter, browsers, or any Vega-compatible tool

## Installation

```bash
pip install h2o_autoviz
```

Autoviz requires **Java 21** at runtime (the visualization engine is implemented in Java; the Python library calls into it via [JPype](https://jpype.readthedocs.io/)). [Eclipse Temurin](https://adoptium.net/) is the recommended distribution. JPype auto-detects the JDK from the system path; if it cannot find it, set the `JAVA_HOME` environment variable:

```bash
export JAVA_HOME=/path/to/jdk-21
```

For Jupyter notebook rendering, install with the optional visualization extra:

```bash
pip install h2o_autoviz[viz]
```

To export visualizations as PNG, SVG, or PDF, install the export extra (includes [vl-convert](https://github.com/vega/vl-convert)):

```bash
pip install h2o_autoviz[export]
```

## Quick Start

```python
from h2o_autoviz import Autoviz

viz = Autoviz()

# Analyze data and get the most statistically interesting visualizations
result = viz.autoviz("data.csv")

# Access recommended transformations from the result
result.transformations.transforms  # e.g. {"AGE": "log", "INCOME": "square_root"}

# Generate individual visualizations (returned as Vega-Lite specs)
spec = viz.histogram("data.csv", variable_name="age")
spec = viz.scatterplot("data.csv", x_variable_name="income", y_variable_name="spending")
spec = viz.boxplot("data.csv", variable_name="salary", group_variable_name="department")
```

### Rendering in Jupyter

Use `show()` to render any spec directly in a notebook cell:

```python
spec = viz.histogram("data.csv", variable_name="age")
spec.show()
```

Or use `visualize()` to generate and render all recommended charts as a composite [Altair](https://altair-viz.github.io/index.html) visualization:

```python
result = viz.visualize("data.csv")
result.show()
```

### Saving to File

Save any visualization directly to a file. The format is inferred from the file extension:

```python
spec = viz.histogram("data.csv", variable_name="age")
spec.save("histogram.html")
spec.save("histogram.png")   # requires h2o_autoviz[export]

result = viz.visualize("data.csv")
result.save("dashboard.html")
```

Supported formats: `json`, `html`, `png`, `svg`, `pdf`. Image formats (`png`, `svg`, `pdf`) require the `export` extra.

### Altair Customization

Convert any spec to an [Altair](https://altair-viz.github.io/index.html) chart object for further customization:

```python
chart = spec.to_chart()
chart = chart.properties(title="Custom Title: Age Distribution")
chart
```

See [py/examples/example.ipynb](py/examples/example.ipynb) for a complete walkthrough.

## Automatic Visualizations

When you call `viz.vizualize()`, the system analyzes your dataset and produces a ranked set of visualizations based on what is statistically interesting. These may include:

| Visualization | What it reveals |
| --- | --- |
| **Correlated Scatterplots** | Feature pairs ranked by squared Pearson correlation |
| **Spikey Histograms** | Columns with inordinate numbers of a single value (e.g., zeros) |
| **Skewed Histograms** | Highly asymmetric distributions that are candidates for transformation |
| **Varying Boxplots** | Unusual variability across categories (robust one-way ANOVA) |
| **Heteroscedastic Boxplots** | Unequal variance across groups (Brown-Forsythe test) |
| **Biplots** | PCA-based scatterplots revealing multivariate structure |
| **Outliers** | Dot plots with anomalous values highlighted |
| **Correlation Graph** | Network of all pairwise correlations (Pearson, ICC, Cramer's V) |
| **Parallel Coordinates** | Multi-variable comparison with optional k-Means clustering |
| **Radar Plot** | Radial comparison with multivariate outlier profiles |
| **Data Heatmap** | SVD-permuted matrix visualization of the dataset |
| **Missing Values Heatmap** | Patterns in missing data |
| **Gaps Histogram** | Detection of mixture distributions via the Wainer-Schacht algorithm |

## Individual Visualizations

You can also request specific chart types directly. Each method returns a `VegaLiteSpec`:

```python
from h2o_autoviz import Autoviz

viz = Autoviz()

# Histogram with transformation
spec = viz.histogram("data.csv", variable_name="income", transformation="log")

# Scatterplot
spec = viz.scatterplot("data.csv", x_variable_name="x", y_variable_name="y")

# Bar chart (use mark="point" for Cleveland dot plot)
spec = viz.bar_chart("data.csv", x_variable_name="category")

# Parallel coordinates with clustering
spec = viz.parallel_coordinates_plot("data.csv", cluster=True)

# Heatmap with SVD reordering
spec = viz.heatmap("data.csv", permute=True)

# PCA biplot
spec = viz.principal_components_plot("data.csv", cluster=True)

# Boxplot with grouping
spec = viz.boxplot("data.csv", variable_name="value", group_variable_name="group")

# Regression
spec = viz.linear_regression("data.csv", x_variable_name="x", y_variable_name="y")
spec = viz.loess_regression("data.csv", x_variable_name="x", y_variable_name="y", bandwidth=0.5)

# Distribution analysis
spec = viz.distribution_plot("data.csv", x_variable_name="x", subtype="probability_plot")

# Autocorrelation
spec = viz.autocorrelation_plot("data.csv", x_variable_name="x", subtype="acf")

# Others
spec = viz.dotplot("data.csv", variable_name="x")
spec = viz.pie_chart("data.csv", variable_name="category")
spec = viz.scatterplot_matrix("data.csv", cluster=True)
```

## Recommender

The `viz.autoviz()` response includes data quality recommendations alongside the visualization specs. These are actionable insights for modeling:

```python
result = viz.autoviz("data.csv")

# Recommended transformations (e.g. {"AGE": "log", "LIMIT_BAL": "square_root"})
result.transformations.transforms

# Detected outliers as Vega-Lite specs, keyed by variable name
result.outliers
```

What the recommender analyzes:

- **Transformation suggestions** -- log, square root, inverse, or Yeo-Johnson variants, selected by comparing robust skewness before and after
- **Outlier cutoff values** -- upper and lower tail values computed via the generalized Extreme Studentized Deviate (ESD) test
- **Duplicate columns** -- pairs with squared Pearson correlation > 0.99
- **Constants** -- columns containing a single value
- **Missing value and zero percentages** -- columns with notable proportions

## How It Works

Autoviz's visualization engine is written in Java for performance, and also because it was technology of choice of Leland Wilkinson. The Python package (`h2o_autoviz`) calls into it directly via [JPype](https://jpype.readthedocs.io/) -- there is no network layer or subprocess involved. The JAR is bundled inside the Python wheel.

```text
autoviz/
├── library/       # Java visualization engine -- statistical algorithms,
│                  #   data aggregation, and Vega-Lite spec generation
├── integrated/    # Wraps the engine with an HTTP server for standalone use
├── py/            # Python package (h2o_autoviz) -- thin JPype wrapper
│                  #   with optional Altair rendering for Jupyter
└── examples/      # API documentation and example notebooks
```

## Development

### Building from source

Requires **Python 3.11+**, **Java 21**, and **uv** ([install](https://docs.astral.sh/uv/)).

```bash
git clone https://github.com/h2oai/autoviz.git
cd autoviz

# Build the Java JAR and install Python dependencies
make install
```

This builds the visualization engine JAR (placed in `dist/` and `py/libs/`), then installs the Python package with all dependencies via `uv sync`.

### Using the Java JAR directly

The visualization engine can also be run as a standalone HTTP server, independent of Python. The JAR accepts visualization requests over HTTP and returns Vega-Lite JSON:

```bash
# Build the JAR
make build-jar

# Start the HTTP server (default: 127.0.0.1:12346)
java -jar dist/autoviz.jar

# With custom address/port
java -jar dist/autoviz.jar -a 0.0.0.0 -p 8080

# Get version
java -jar dist/autoviz.jar -v
```

Send visualization requests via HTTP:

```bash
curl -X POST http://127.0.0.1:12346 \
  -d '{"data":{"uri":"data.csv"},"graphic":{"type":"autoviz"}}'
```

See [DEVELOPMENT.md](DEVELOPMENT.md) for the full project structure, build system details, and contributing guidelines.

## References

- Groeneveld, R.A. and Meeden, G. (1984). *Measuring Skewness and Kurtosis.* The Statistician, 33, 391-399.
- Wilkinson, L. (1999). *Statistical Methods in Psychology Journals: Guidelines and Explanations.* American Psychologist, 54(8), 594-604.
- Wilkinson, L. (2005). *The Grammar of Graphics* (2nd ed.). Springer.
- Wilkinson, L., Anand, A., and Grossman, R. (2005). *Graph-Theoretic Scagnostics.* IEEE InfoVis.
- Wilkinson, L. (2018). *Visualizing Big Data Outliers Through Distributed Aggregation.* IEEE Transactions on Visualization and Computer Graphics, 24(1), 256-266.
- Wilkinson, L. and Luo, H. (2022). *A Distance-Preserving Matrix Sketch.* Journal of Computational and Graphical Statistics, 31(4), 945-959.


---

<table align="center">
  <tr>
    <td width="200">
      <a href="https://h2o.ai/leland/">
        <img src="https://h2o.ai/leland/_jcr_content/root/container/section_778380187/par/advancedcolumncontro/columns0/image.coreimg.jpeg/1699552979421/900x890-leland.jpeg" alt="Leland Wilkinson" width="200">
      </a>
    </td>
    <td>
      <em>
        In memory of <a href="https://h2o.ai/leland/">Leland Wilkinson</a> (1944 -- 2021).<br>
        Creator of SYSTAT, author of <i>The Grammar of Graphics</i>, H2O.ai Fellow,
        and the mind behind Autoviz -- the last project he poured his energy into.<br><br>
        Leland spent a lifetime making data speak through visualization,
        from the first heatmap on a microcomputer to the algorithms in this repository.
        His colleagues remember him as brilliant and humble in equal measure --
        always eager to walk to the whiteboard for anyone, regardless of who asked.<br><br>
        This project is dedicated to his memory.
      </em>
    </td>
  </tr>
</table>

<p align="center">
  Built with care at <a href="https://h2o.ai">H2O.ai</a>
</p>
