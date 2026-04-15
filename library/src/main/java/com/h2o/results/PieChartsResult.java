package com.h2o.results;

import java.util.List;
import java.util.Map;

public class PieChartsResult {
	/* Vega JSON */
	/* vega-lite has no pie chart function
	This implementation is based on a trick devised by Jo Wood @ https://github.com/vega/vega-lite/issues/408
	 */
	public class Vega extends PieChartsResult {
		public String schema;
		public Map<String, Map<String, String>> config;
		public Map<String, Object> projection;
		public Map<String, Object> data;
		public Map<String, String> mark;
		public Map<String, Map<String, List>> encoding;
		public Integer width;
		public Integer height;
	}
}
