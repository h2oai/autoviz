package com.h2o.results;

import java.util.List;
import java.util.Map;

public class LinearRegressionsResult {
	/* Vega JSON */
	public class Vega extends LinearRegressionsResult {
		public String schema;
		public Map<String, List> data;
		public List<Map> layer;
	}
}
