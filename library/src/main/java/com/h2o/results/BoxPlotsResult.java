package com.h2o.results;

import java.util.List;
import java.util.Map;

public class BoxPlotsResult {
	/* Vega JSON */
	public class Vega extends BoxPlotsResult {
		public String schema;
		public Map<String, List> data;
		public Map<String, Map<String, List>> encoding;
		public List<Map> layer;
		public Map<String, Object> mark;
	}
}
