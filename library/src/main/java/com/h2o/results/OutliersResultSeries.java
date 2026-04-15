package com.h2o.results;

import java.util.List;
import java.util.Map;

public class OutliersResultSeries extends OutliersResult {
    /* Vega JSON */
    public class Vega extends OutliersResultSeries {
        public String schema;
        public Map<String, List> data;
        public List<Map> layer;
    }
}
