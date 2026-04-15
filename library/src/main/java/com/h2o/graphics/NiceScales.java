package com.h2o.graphics;

import java.util.Map;

import com.h2o.Parameters;
import com.h2o.results.NiceScaleResult;
import com.h2o.util.LinearScale;
import com.h2o.util.Scales;

public class NiceScales {

	public NiceScales() {
	}

	public NiceScaleResult compute(Parameters parameters) {
		int nTicks = 0;
		double dataMin = 0;
		double dataMax = 0;
		/* get parameters */
		if (parameters != null) {
			if (parameters.number_of_ticks > 0)
				nTicks = parameters.number_of_ticks;
			if (parameters.data_min != null)
				dataMin = parameters.data_min;
			if (parameters.data_max != null)
				dataMax = parameters.data_max;
		}

		if (dataMin >= dataMax)
			throw new IllegalArgumentException("illegal data minimum and maximum");

		NiceScaleResult result = new NiceScaleResult();

		double niceness = 0;
		double[] dataLimits = new double[] { dataMin, dataMax };
		Map<String, Double> bestScale = null;
		int minTicks = 3;
		int maxTicks = 11;
		if (nTicks > 0) {
			minTicks = nTicks;
			maxTicks = nTicks + 1;
		}

		for (int numTicks = minTicks; numTicks < maxTicks; numTicks++) {
			Map<String, Double> scale = LinearScale.compute(dataLimits, numTicks, .6);
			double scaleNiceness = scale.get("niceness");
			if (numTicks == minTicks || scaleNiceness > niceness) {
				niceness = scaleNiceness;
				bestScale = scale;
			}
		}

		result.scale_min = bestScale.get("scaleMin");
		result.scale_max = bestScale.get("scaleMax");
		result.number_of_ticks = bestScale.get("numTicks");
		return result;
	}

}
