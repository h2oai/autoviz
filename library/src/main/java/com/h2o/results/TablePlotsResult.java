package com.h2o.results;

import java.util.List;

public class TablePlotsResult {
	public Integer number_of_rows;
	public Integer number_of_columns;
	public List<Object> columns;
	public List<String> column_names;
	public List<Boolean> is_categorical_column;
	public List<Long> counts;
}