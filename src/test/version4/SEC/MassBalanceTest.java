package version4.SEC;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.*;

/** share and concentration of the injected material in a selection of SEC frames */
public class MassBalanceTest {

    /** baseline 1 plus a Gaussian peak of the given area (in frames x signal), with noise */
    static double[] trace(int n, double centre, double width, double area, double noise, long seed) {
        Random rng = new Random(seed);
        double[] s = new double[n];
        for (int i = 0; i < n; i++) {
            double g = Math.exp(-0.5*Math.pow((i - centre)/width, 2))/(width*Math.sqrt(2*Math.PI));
            s[i] = 1 + area*g + noise*rng.nextGaussian();
        }
        return s;
    }

    static int[] buffers(int from, int to) {
        int[] b = new int[to - from + 1];
        for (int i = 0; i < b.length; i++) b[i] = from + i;
        return b;
    }

    @Test
    public void fractionOfASymmetricPeak() {
        double[] s = trace(600, 300, 10, 5, 1e-4, 1);
        // +/- 1 sigma holds 68.3% of a Gaussian
        MassBalance.Result r = MassBalance.compute(s, buffers(20, 120), 290, 310, null, null, null, 0);
        assertEquals(0.70, r.fraction, 0.02);       // 21 whole frames: +/- 1.05 sigma
        assertFalse(r.hasConcentration());
        assertEquals(300, r.strongestFrame, 1);
    }

    @Test
    public void concentrationsFromTheInjection() {
        double[] s = trace(600, 300, 10, 5, 1e-4, 2);
        // 31 uL of 7 mg/mL = 217 ug; 180 uL/min x 1.1 s = 3.3 uL per frame
        MassBalance.Result r = MassBalance.compute(s, buffers(20, 120), 0, 599, 31.0, 7.0, 180.0, 1.1);
        assertEquals(1.0, r.fraction, 1e-9);
        assertEquals(217, r.injectedUg, 1e-9);
        assertEquals(3.3, r.frameVolumeUl, 1e-9);
        // apex of a Gaussian: mass / (sqrt(2 pi) sigma dV)
        double apex = 217/(Math.sqrt(2*Math.PI)*10*3.3);
        assertEquals(apex, r.apexMgPerMl, 0.01*apex);
        assertEquals(apex, r.maxMgPerMl, 0.01*apex);

        MassBalance.Result centre = MassBalance.compute(s, buffers(20, 120), 290, 310, 31.0, 7.0, 180.0, 1.1);
        assertEquals(centre.regionUg/(21*3.3), centre.meanMgPerMl, 1e-12);
        assertEquals(7.0/centre.meanMgPerMl, centre.dilution, 1e-12);
        assertTrue(centre.minMgPerMl < centre.meanMgPerMl && centre.meanMgPerMl < centre.maxMgPerMl);
    }

    @Test
    public void twoPeaksShareTheInjection() {
        double[] a = trace(600, 200, 8, 1, 1e-4, 3), b = trace(600, 350, 10, 3, 0, 4);
        double[] s = new double[600];
        for (int i = 0; i < 600; i++) s[i] = a[i] + b[i] - 1;
        MassBalance.Result first = MassBalance.compute(s, buffers(20, 120), 170, 230, null, null, null, 0);
        MassBalance.Result second = MassBalance.compute(s, buffers(20, 120), 310, 390, null, null, null, 0);
        assertEquals(0.25, first.fraction, 0.01);
        assertEquals(0.75, second.fraction, 0.01);
    }

    @Test
    public void baselineWithoutBufferFrames() {
        double[] s = trace(600, 300, 10, 5, 1e-4, 5);
        MassBalance.Result r = MassBalance.compute(s, new int[0], 290, 310, null, null, null, 0);
        assertEquals(0.70, r.fraction, 0.02);
        assertEquals(1.0, r.baseline, 1e-3);
    }

    @Test
    public void missingRunDetailsGiveNoConcentration() {
        double[] s = trace(600, 300, 10, 5, 1e-4, 6);
        assertFalse(MassBalance.compute(s, buffers(20, 120), 290, 310, 31.0, 7.0, null, 1.1).hasConcentration());
        assertFalse(MassBalance.compute(s, buffers(20, 120), 290, 310, 31.0, 7.0, 180.0, 0).hasConcentration());
        assertNull(MassBalance.compute(new double[600], buffers(20, 120), 290, 310, null, null, null, 0));
    }

    @Test
    public void panelTextIsShort() {
        double[] s = trace(600, 300, 10, 5, 1e-4, 7);
        MassBalance.Result r = MassBalance.compute(s, buffers(20, 120), 290, 310, 31.0, 7.0, 180.0, 1.1);
        assertEquals(String.format(java.util.Locale.ROOT, "%.0f%% of injected material", 100*r.fraction), r.fractionText());
        assertTrue(r.concentrationText(), r.concentrationText().matches("[0-9.]+ mg/mL, [0-9.]+\u00d7 dilution"));
        assertNull(MassBalance.compute(s, buffers(20, 120), 290, 310, null, null, null, 0).concentrationText());
    }
}
