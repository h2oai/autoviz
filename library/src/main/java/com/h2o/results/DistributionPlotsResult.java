package com.h2o.results;

import java.util.List;
import java.util.Map;

public class DistributionPlotsResult {
	/* Vega JSON */
	public class Vega extends DistributionPlotsResult {
		public String schema;
		public Map<String, List> data;
		public Map<String, Object> mark;
		public Map<String, Map<String, List>> encoding;
	}
}
