package com.h2o.results;

import java.util.List;
import java.util.Map;

public class PrincipalComponentsResult {
	/* Vega JSON */
	public class Vega extends PrincipalComponentsResult {
		public String schema;
		public Map<String, List> data;
		public String mark;
		public Map<String, Map<String, List>> encoding;
		public List<String> variable_names;
	}
}
