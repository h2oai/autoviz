package com.h2o.results;

import java.util.List;
import java.util.Map;

public class DotplotsResult {
    /* Vega JSON */
    public class Vega extends DotplotsResult {
        public String schema;
        public Map<String, List> data;
        public Map<String, Object> mark;
        public Map<String, Map<String, List>> encoding;
        public Map<String, List> scale;
    }
}