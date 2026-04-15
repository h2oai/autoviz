package com.h2o.results;

import com.h2o.Globals;

import java.util.List;
import java.util.Map;

public class AutocorrelationsResult {
    /* VEGA JSON */
    public class Vega extends AutocorrelationsResult {
        public String schema = Globals.VEGA_LITE_SCHEMA;
        public Map<String, List> data;
        public String title;
        public String mark;
        public Map<String, Map<String, List>> encoding;
    }
}


