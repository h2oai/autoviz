package com.h2o;

import com.h2o.data.Table;

import java.io.FileNotFoundException;


public class Server {
	Table table;

	public Server() {
	}

	public String getGraphics(String inputJSON) throws FileNotFoundException {
		return Processor.getGraphics(inputJSON);
	}
}
