# Development Guide

This guide covers the development setup, project structure, and workflows for contributing to Autoviz.

## Technology Stack

| Component | Technology | Purpose |
|---|---|---|
| **Core engine** | Java 21, Gradle 8 | Visualization algorithms, statistical computations, Vega-Lite spec generation |
| **Python wrapper** | Python 3.11+, JPype 1.6 | Python API bridging to the JVM |
| **Visualization rendering** | Altair 5.5+, Vega-Lite | Optional chart rendering in Jupyter notebooks |
| **Build tools** | Gradle (Java), uv + hatchling (Python) | Compilation, packaging, dependency management |
| **Testing** | JUnit 4 (Java), pytest 8 (Python) | Unit and integration testing |
| **Code coverage** | JaCoCo (Java), pytest-cov (Python) | Test coverage reporting |
| **Linting** | Gradle check (Java), ruff (Python) | Code quality and formatting |
| **CI/CD** | GitHub Actions | Automated testing, building, and artifact publishing |

## Prerequisites

- **Java 21** -- [Eclipse Temurin](https://adoptium.net/) recommended
- **Python 3.11+** -- 3.11, 3.12, 3.13, or 3.14
- **uv** -- Python package manager ([install guide](https://docs.astral.sh/uv/))
- **GNU Make**
- **Git**

## Getting Started

```bash
git clone https://github.com/h2oai/autoviz.git
cd autoviz

# Build the Java JAR (skips tests for speed)
make build-jar

# Install Python dependencies and link the JAR
make install
```

The `make install` target builds the JAR, copies it to `py/libs/`, and runs `uv sync` in the Python directory.

## Project Structure

```
autoviz/
├── library/                        # Core Java library
│   ├── src/main/java/com/h2o/
│   │   ├── Main.java              # CLI entry point
│   │   ├── Processor.java         # JSON request processor
│   │   ├── data/                  # Data sources (CSV, NFF, H2O)
│   │   ├── graphics/              # 21 visualization type implementations
│   │   ├── results/               # Result formatting
│   │   └── util/                  # Shared utilities
│   ├── src/test/java/com/h2o/
│   └── build.gradle
│
├── integrated/                     # HTTP server (standalone JAR)
│   ├── src/main/java/ai/h2o/autoviz/
│   │   ├── server/Server.java     # HTTP server (port 12346)
│   │   └── models/                # API models
│   └── build.gradle
│
├── py/                             # Python package
│   ├── h2o_autoviz/
│   │   ├── autoviz.py             # Main API class
│   │   ├── models.py              # Data models
│   │   ├── visualization.py       # Altair/Vega-Lite rendering
│   │   └── _version.py
│   ├── tests/
│   │   ├── conftest.py            # JVM lifecycle fixtures
│   │   ├── test_autoviz.py
│   │   └── test_visualization.py
│   ├── pyproject.toml
│   └── Makefile
│
├── .github/workflows/              # CI pipeline
│   ├── pipeline.yaml              # Orchestration
│   ├── java-build.yaml
│   ├── java-test.yaml
│   ├── java-lint.yaml
│   ├── py-test.yaml
│   ├── py-lint.yaml
│   └── py-client.yaml
│
├── Makefile                        # Root build targets
├── Dockerfile
└── build.gradle                    # Root Gradle config
```

## Common Commands

All commands are available from the project root via `make`:

```bash
make help                # Show all available targets

# Building
make build-jar           # Build the Java JAR only
make build               # Clean + build JAR + Python wheel
make install             # Build JAR + install Python deps
make clean               # Remove all build artifacts

# Testing
make test                # Run all tests (Java + Python)
make test-java           # Run Java tests only
make test-py             # Run Python tests only
make test-coverage       # Run all tests with coverage reports
make test-coverage-java  # Java coverage only

# Code Quality
make lint                # Lint all code (Java + Python)
make lint-java           # Lint Java only
make lint-py             # Lint Python only
make lint-fix            # Auto-fix lint issues (Python)
make format              # Format code (Python)
```

## Java Development

The Java codebase is split into two Gradle subprojects:

- **`autoviz-library`** -- the core visualization engine, stateless and embeddable
- **`autoviz-integrated`** -- wraps the library with an HTTP server, built as a fat JAR via the ShadowJar plugin

### Key dependencies

| Dependency | Purpose |
|---|---|
| Gson 2.12 | JSON serialization/deserialization |
| Commons Lang3 / Collections4 | General utilities |
| Log4j 2 | Logging |
| JUnit 4.13 | Testing |
| JaCoCo | Code coverage |

### Running the server locally

```bash
./gradlew :autoviz-integrated:run
```

The server starts on `127.0.0.1:12346` by default. Server options:

| Flag | Default | Description |
|---|---|---|
| `-a, --address` | `127.0.0.1` | Bind address |
| `-p, --port` | `12346` | Port |
| `-t, --timeout` | `1800000` (30 min) | Request timeout in ms |
| `-d, --drop` | `0` (disabled) | Drop graphics larger than N bytes |

## Python Development

The Python package (`h2o_autoviz`) uses [JPype](https://jpype.readthedocs.io/) to bridge into the JVM, calling the Java visualization engine directly without a network layer.

### Setup

```bash
cd py
uv sync                  # Install all dependencies (including dev groups)
```

The JAR must be present in `py/libs/` for the Python package to function. `make install` from the project root handles this automatically.

### Key dependencies

| Dependency | Purpose |
|---|---|
| JPype1 ~1.6.0 | Java-Python bridge |
| altair >=5.5.0 | Vega-Lite rendering (optional, install via `pip install h2o_autoviz[viz]`) |

### Running tests

```bash
cd py
make test                # Run pytest
make test-coverage       # Run with coverage report
```

### Linting and formatting

```bash
cd py
make lint                # Check with ruff + ty
make lint-fix            # Auto-fix ruff issues
make format              # Format with ruff
```
