package com.h2o.results;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ParallelCoordinatesResult {
	/* Vega JSON */
	public class Vega extends ParallelCoordinatesResult {
		public String schema;
		public Map<String, List> data;
		public Map<String, String> mark;
		public Map<String, Map<String, List>> encoding;
		public Integer width;
		public Integer height;
	}
}
