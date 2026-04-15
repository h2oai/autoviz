package com.h2o.results;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ScatterplotMatrixResult {
	/* Vega JSON */
	public class Vega extends ScatterplotMatrixResult {
		public String schema;
		public Map<String, List> repeat;
		public Map<String, Object> spec;
		public Map<String, Object> config;
	}
}
