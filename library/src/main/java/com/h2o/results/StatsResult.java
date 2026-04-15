package com.h2o.results;

import java.util.List;

public class StatsResult {
	public int number_of_rows;
	public int number_of_columns;
	public List<Boolean> column_is_categorical;
	public List<String> column_names;
	public List<List<Object>> columns;
}
