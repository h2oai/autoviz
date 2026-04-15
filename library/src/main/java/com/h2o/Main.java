package com.h2o;

import java.io.FileNotFoundException;
import java.util.logging.Logger;
import java.util.logging.Level;

public class Main {

	public static void main(String[] args) {
		Logger logger = Logger.getAnonymousLogger();
		Server server = new Server();
		try {
			server.getGraphics(args[0]);
		} catch	(FileNotFoundException e) {
			logger.log(Level.SEVERE, "Processing the visualization failed: ", e);
		}
	}
}
