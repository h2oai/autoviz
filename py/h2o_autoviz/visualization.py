# Copyright 2017-2026 H2O.ai, Inc. All rights reserved.
"""Altair-based layout and composition for autoviz visualizations."""

from __future__ import annotations

import pathlib
from typing import Any
from typing import Protocol

try:
    import altair as _altair
except ImportError:
    _altair = None  # ty: ignore[invalid-assignment]

SAVE_FORMATS: frozenset[str] = frozenset({"json", "html", "png", "svg", "pdf"})


class VegaLiteSpecLike(Protocol):
    def to_dict(self) -> dict[str, Any]: ...


class VegaLiteRenderable:
    """Wraps a Vega-Lite spec dict for direct rendering in Jupyter.

    Bypasses Altair's schema validation by providing the spec directly
    to the Jupyter frontend via the Vega-Lite MIME type.
    """

    _NO_VIZ_BUNDLE: dict[str, Any] = {"text/plain": "No visualizations were generated."}

    def __init__(self, spec: dict[str, Any] | None) -> None:
        self._spec = spec

    def _repr_mimebundle_(self, **kwargs: Any) -> dict[str, Any]:
        if self._spec is None:
            return self._NO_VIZ_BUNDLE
        return {"application/vnd.vegalite.v5+json": self._spec}


CHARTS_PER_ROW = 3
CHART_WIDTH = 250
CHART_HEIGHT = 200


def build_visualization(
    sections: list[tuple[str, list[VegaLiteSpecLike]]],
) -> Any:
    """Build a composite Altair chart from sectioned Vega-Lite specs.

    Each section is rendered as a titled vertical group. Charts within
    a section are laid out in rows of ``CHARTS_PER_ROW``.

    Args:
        sections: List of ``(title, specs)`` tuples where each spec
            implements ``to_dict()``.

    Returns:
        A composite ``altair.VConcatChart``, or ``None`` when *sections*
        is empty.

    Raises:
        ImportError: If the ``altair`` package is not installed.
    """
    _require_altair()
    if not sections:
        return None

    return _altair.vconcat(*[_build_section(title, specs) for title, specs in sections])


def _build_section(title: str, specs: list[VegaLiteSpecLike]) -> Any:
    altair_charts = [
        # Strip $schema — Altair forbids it on nested charts inside hconcat/vconcat.
        spec_to_chart(
            {k: v for k, v in spec.to_dict().items() if k != "$schema"}
        ).properties(width=CHART_WIDTH, height=CHART_HEIGHT)
        for spec in specs
    ]
    rows = [
        _altair.hconcat(*altair_charts[idx : idx + CHARTS_PER_ROW])
        for idx in range(0, len(altair_charts), CHARTS_PER_ROW)
    ]
    return _altair.vconcat(*rows, title=title)


def spec_to_chart(spec_dict: dict[str, Any]) -> Any:
    _require_altair()
    return _altair.Chart.from_dict(spec_dict)


def infer_format(path: str) -> str:
    ext = pathlib.PurePath(path).suffix.lstrip(".").lower()
    if not ext:
        raise ValueError(
            "Cannot infer format from file path without extension. "
            "Specify the format explicitly."
        )
    return ext


def save_chart(chart: Any, path: str, fmt: str | None) -> None:
    resolved = fmt.lower() if fmt else infer_format(path)
    if resolved not in SAVE_FORMATS:
        raise ValueError(
            f"Unsupported format {resolved!r}. "
            f"Supported: {', '.join(sorted(SAVE_FORMATS))}"
        )
    chart.save(path, format=resolved)


def _require_altair() -> None:
    if _altair is None:
        raise ImportError(
            "altair is required for visualization. "
            "Install with: pip install h2o_autoviz[viz]"
        )
