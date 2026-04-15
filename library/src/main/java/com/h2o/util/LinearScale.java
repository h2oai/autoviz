package com.h2o.util;

import com.h2o.Globals;

import java.util.HashMap;
import java.util.Map;

public class LinearScale extends Scales {

	public static Map<String, Double> bestLinearScale(double[] dataLimits) {
		double minCover = .8;
		Map<String, Double> bestScale = LinearScale.compute(dataLimits, 3, minCover);
		double bestNiceness = 0;
		for (int numTicks = 3; numTicks < 12; numTicks++) {
			Map<String, Double> scale = LinearScale.compute(dataLimits, numTicks, minCover);
			double niceness = scale.get("niceness");
			if (numTicks == 3 || niceness > bestNiceness) {
				bestNiceness = niceness;
				bestScale = scale;
			}
		}
		return bestScale;
	}

	public static Map<String, Double> compute(double[] dataLimits, double numTicks, double minCover) {
		double[] radix = { 1, 5, 2, 2.5, 3, 4, 1.5, 7, 6, 8, 9 };
		double dataMin = dataLimits[0];
		double dataMax = dataLimits[1];
		double range = dataMax - dataMin;
		double delta = range / (numTicks - 1);
		double base = Math.floor(Math.log(delta) / Math.log(10));
		double dbase = Math.pow(10.0, base);
		double sMin = dataMin;
		double sMax = dataMax;
		double sDelta = delta;
		double sNice = 0;
		if (dataMin < dataMax) {
			for (int i = 0; i < radix.length; i++) {
				double tDelta = radix[i] * dbase;
				double tMin = Math.floor(dataMin / tDelta) * tDelta;
				double tMax = tMin + (numTicks - 1) * tDelta;
				if (tMin <= dataMin && tMax >= dataMax) {
					double roundness = 1.0
							- (double) (i - containsZero(numTicks, sMin, sMax, sDelta)) / (double) radix.length;
					double coverage = (dataMax - dataMin) / (tMax - tMin);
					if (coverage > minCover) {
						double tNice = roundness + coverage;
						if (tMin == -tMax || tMin == 0 || tMax == 1 || tMax == 100)
							tNice++;
						if (tMin == 0 && tMax == 1 || tMin == 0 && tMax == 100)
							tNice++;
						if (tNice > sNice) {
							sMin = tMin;
							sMax = tMax;
							sDelta = tDelta;
							sNice = tNice;
						}
					}
				}
			}
		}
		Map<String, Double> scale = new HashMap<String, Double>();
		scale.put("scaleMin", sMin);
		scale.put("scaleMax", sMax);
		scale.put("numTicks", numTicks);
		scale.put("niceness", sNice);
		return scale;
	}

	private static int containsZero(double numTicks, double sMin, double sMax, double sDelta) {
		double tick = sMin;
		for (int i = 0; i < numTicks; i++) {
			if (Math.abs(tick) < Globals.FUZZ)
				return 1;
			tick += sDelta;
			if (tick > sMax)
				return 0;
		}
		return 0;
	}
}
