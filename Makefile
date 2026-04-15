.DEFAULT_GOAL := help

PY_DIR := py

.PHONY: help
help:
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "\033[36m%-30s\033[0m %s\n", $$1, $$2}'

.PHONY: clean
clean: ## Cleans all build artifacts.
	./gradlew clean
	rm -rf dist $(PY_DIR)/dist $(PY_DIR)/libs

.PHONY: install
install: build-jar ## Builds the JAR and installs all Python dependencies.
	$(MAKE) -C $(PY_DIR) install

.PHONY: build-jar
build-jar: ## Builds the JAR file.
	./gradlew :autoviz-integrated:build -x test

.PHONY: build
build: clean build-jar ## Builds all components.
	cd $(PY_DIR) && uv build

.PHONY: format
format: ## Reformats code.
	$(MAKE) -C $(PY_DIR) format

.PHONY: lint-java
lint-java: ## Lints Java code.
	./gradlew check -x test

.PHONY: lint-py
lint-py: ## Lints Python code.
	$(MAKE) -C $(PY_DIR) lint

.PHONY: lint
lint: lint-java lint-py ## Lints all code.

.PHONY: lint-fix
lint-fix: ## Fixes lint issues.
	$(MAKE) -C $(PY_DIR) lint-fix

.PHONY: test-java
test-java: ## Runs Java tests.
	./gradlew test

.PHONY: test-py
test-py: ## Runs Python tests.
	$(MAKE) -C $(PY_DIR) test

.PHONY: test
test: test-java test-py ## Runs all tests.

.PHONY: trivy-scan-java
trivy-scan-java: ## Scans Java dependencies with Trivy.
	trivy fs --scanners vuln --skip-dirs=py .
	trivy fs --scanners vuln --exit-code 1 --severity HIGH,CRITICAL --quiet --skip-dirs=py .

.PHONY: trivy-scan-py
trivy-scan-py: ## Scans Python dependencies with Trivy.
	trivy fs --scanners vuln $(PY_DIR)
	trivy fs --scanners vuln --exit-code 1 --severity HIGH,CRITICAL --quiet $(PY_DIR)

.PHONY: trivy-scan
trivy-scan: trivy-scan-java trivy-scan-py ## Scans all dependencies with Trivy.

.PHONY: lock-java
lock-java: ## Generates Gradle dependency lock files.
	./gradlew :autoviz-library:dependencies --write-locks :autoviz-integrated:dependencies --write-locks

.PHONY: test-coverage-java
test-coverage-java: ## Runs Java tests with coverage report.
	./gradlew :autoviz-library:jacocoTestReport :autoviz-library:jacocoCoverageConsole

.PHONY: test-coverage
test-coverage: test-coverage-java ## Runs all tests with coverage report.
	$(MAKE) -C $(PY_DIR) test-coverage
