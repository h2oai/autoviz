.DEFAULT_GOAL := help

JAR := libs/autoviz.jar

.PHONY: help
help:
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "\033[36m%-30s\033[0m %s\n", $$1, $$2}'

.PHONY: check-jar
check-jar:
	@test -f $(JAR) || (echo "Error: $(JAR) not found. Run 'make build' from the root directory first." && exit 1)

.PHONY: clean
clean: ## Cleans build artifacts.
	rm -rf dist libs

.PHONY: sync
sync: check-jar ## Syncs all dependencies and updates the lockfile.
	uv sync --all-groups --all-extras

.PHONY: install
install: check-jar ## Installs the virtual environment and all dependencies.
	uv sync --all-groups --locked --all-extras

.PHONY: build
build: check-jar ## Builds the wheel.
	rm -rf dist
	uv build

.PHONY: format
format: ## Alias for lint-fix.
	$(MAKE) lint-fix

.PHONY: sync-lint
sync-lint: ## Syncs lint dependencies.
	uv sync --all-groups --all-extras --no-install-project --frozen --inexact

.PHONY: lint
lint: sync-lint ## Lints python code using ruff and ty.
	uv run --no-project ruff format --check .
	uv run --no-project ruff check .
	uv run --no-project ty check

.PHONY: lint-fix
lint-fix: sync-lint ## Fixes lint issues using ruff.
	uv run --no-project ruff format .
	uv run --no-project ruff check . --fix

.PHONY: trivy-scan
trivy-scan: ## Scans Python dependencies with Trivy.
	trivy fs --scanners vuln .
	trivy fs --scanners vuln --exit-code 1 --severity HIGH,CRITICAL --quiet .

.PHONY: test
test: check-jar ## Runs all tests.
	uv run --locked pytest tests

.PHONY: test-coverage
test-coverage: check-jar ## Runs all tests with coverage report.
	uv run --locked pytest --cov=h2o_autoviz --cov-report=term-missing --cov-report=xml tests
