package com.h2o.results;

import java.util.List;
import java.util.Map;

public class LoessRegressionsResult {
	/* Vega JSON */
	public class Vega  extends LoessRegressionsResult {
		public String schema;
		public Map<String, List> data;
		public List<Map> layer;
	}
}
