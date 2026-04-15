package com.h2o.results;

import java.util.List;
import java.util.Map;

public class OutliersResultIID extends OutliersResult {
    /* Vega JSON */
    public class Vega extends OutliersResultIID {
        public String schema;
        public Map<String, List> data;
        public List<Map> layer;
        public List<List<String>> row_indices;
    }
}
