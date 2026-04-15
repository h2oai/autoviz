package com.h2o.results;

import java.util.List;
import java.util.Map;

public class HeatmapsResult {
	/* Vega JSON */
	public class Vega extends HeatmapsResult {
		public String schema;
		public Map<String, List> data;
		public String mark;
		public Map<String, Map<String, List>> encoding;
	}
}
