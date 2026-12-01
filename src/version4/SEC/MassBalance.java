package version4.SEC;

import java.util.Arrays;
import java.util.Locale;

/**
 * How much of the injected material is in a selected range of frames, and at what concentration.
 *
 * <p>The SEC signal trace (each frame's integrated ratio to the buffer, about 1 for buffer) less its
 * baseline is taken as proportional to concentration. Everything that elutes adds up to the injected
 * mass, so a frame's share of the summed signal is its share of the mass:
 * <pre>
 *   fraction in frames a..b = sum_a..b s_i / sum_eluted s_i
 *   (eluted: each stretch of frames rising above 3 sigma, out to where it falls below 1 sigma)
 *   c_i = m_injected s_i / (dV sum_eluted s_i),   dV = flow rate x (exposure + dead time)
 * </pre>
 * Assumes all the injected material elutes (no loss on the column) and one signal-to-mass ratio for
 * everything eluting. The signal weights larger species more, so with aggregates or oligomers in
 * other peaks the fraction in a monomer peak is underestimated.
 */
public final class MassBalance {

    /** frames this many noise sigmas above the baseline count as eluted material */
    public static final double ELUTED_SIGMA = 3;

    public static final class Result {
        public int start, end;                 // selected frames, inclusive
        public int elutedFrames;               // frames counted as eluted material
        public double baseline, noise;
        /** share of all eluted material in the selected frames */
        public double fraction;
        /** frame of the strongest signal in the selection; the scaled average is on its scale */
        public int strongestFrame;
        // only with injected volume, concentration, flow rate and frame time
        public Double injectedUg, regionUg, frameVolumeUl;
        public Double meanMgPerMl, minMgPerMl, maxMgPerMl, apexMgPerMl, dilution;

        public boolean hasConcentration() { return meanMgPerMl != null; }

        /** "39% of injected material" */
        public String fractionText() {
            return String.format(Locale.ROOT, "%.0f%% of injected material", 100*fraction);
        }

        /** "2.12 mg/mL, 4.71× dilution", or null without the run details */
        public String concentrationText() {
            if (!hasConcentration()) return null;
            return String.format(Locale.ROOT, "%s mg/mL, %s\u00d7 dilution", num(meanMgPerMl), num(dilution));
        }

        /** one line, for the status bar */
        public String shortText() {
            String c = concentrationText();
            return c == null ? fractionText() : fractionText() + " :: " + c;
        }

        /** several lines for notes and reports */
        public String report() {
            StringBuilder s = new StringBuilder();
            s.append(String.format(Locale.ROOT, "Mass balance, frames %d-%d (%d frames)%n", start, end, end - start + 1));
            s.append(String.format(Locale.ROOT, "  fraction of eluted material : %.1f%% (%d frames counted as eluted, baseline %.5g)%n",
                    100*fraction, elutedFrames, baseline));
            if (hasConcentration()) {
                s.append(String.format(Locale.ROOT, "  injected                    : %s ug, %s uL per frame%n", num(injectedUg), num(frameVolumeUl)));
                s.append(String.format(Locale.ROOT, "  in the selection            : %s ug%n", num(regionUg)));
                s.append(String.format(Locale.ROOT, "  concentration               : mean %s mg/mL, range %s-%s mg/mL%n",
                        num(meanMgPerMl), num(minMgPerMl), num(maxMgPerMl)));
                s.append(String.format(Locale.ROOT, "  strongest frame %d          : %s mg/mL (scaled average is on this frame's scale)%n",
                        strongestFrame, num(maxMgPerMl)));
                s.append(String.format(Locale.ROOT, "  peak apex of the run        : %s mg/mL%n", num(apexMgPerMl)));
                s.append(String.format(Locale.ROOT, "  dilution (injected / mean)  : %s x%n", num(dilution)));
            }
            s.append("  assumes all injected material elutes and one signal-to-mass ratio for all species\n");
            return s.toString();
        }
    }

    private MassBalance() {}

    /**
     * @param signal        the SEC signal of every frame, by frame index
     * @param bufferFrames  frames used as buffer (their signal sets the baseline), may be empty
     * @param start         first selected frame
     * @param end           last selected frame (inclusive)
     * @param injectionUl   injected volume, or null
     * @param injectedMgPerMl injected concentration (all species), or null
     * @param flowUlPerMin  flow rate, or null
     * @param frameSeconds  exposure plus dead time of a frame, or 0 if unknown
     * @return the result, or null if there is no eluted material or the selection is empty
     */
    public static Result compute(double[] signal, int[] bufferFrames, int start, int end,
                                 Double injectionUl, Double injectedMgPerMl, Double flowUlPerMin, double frameSeconds) {
        int n = signal.length;
        start = Math.max(0, start);
        end = Math.min(n - 1, end);
        if (end < start) return null;

        // baseline and noise from the buffer frames, else from the quieter half of the trace
        double[] quiet = bufferValues(signal, bufferFrames);
        if (quiet.length < 3) {
            double[] sorted = finite(signal);
            Arrays.sort(sorted);
            quiet = Arrays.copyOf(sorted, Math.max(1, sorted.length/2));
        }
        double baseline = median(quiet);
        double[] dev = new double[quiet.length];
        for (int i = 0; i < quiet.length; i++) dev[i] = Math.abs(quiet[i] - baseline);
        double noise = 1.4826*median(dev);
        if (!(noise > 0)) noise = 1e-12;

        // eluted material: every stretch of frames that rises above 3 sigma, out to where it falls below 1 sigma
        double[] s = new double[n];
        for (int i = 0; i < n; i++) s[i] = Double.isFinite(signal[i]) ? signal[i] - baseline : 0;
        boolean[] in = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (s[i] <= ELUTED_SIGMA*noise || in[i]) continue;
            int lo = i, hi = i;
            while (lo > 0 && s[lo - 1] > noise) lo--;
            while (hi < n - 1 && s[hi + 1] > noise) hi++;
            for (int k = lo; k <= hi; k++) in[k] = true;
        }
        double total = 0;
        int eluted = 0;
        for (int i = 0; i < n; i++) if (in[i]) { total += s[i]; eluted++; }
        if (total <= 0) return null;

        Result r = new Result();
        r.start = start;
        r.end = end;
        r.elutedFrames = eluted;
        r.baseline = baseline;
        r.noise = noise;
        double region = 0, max = -Double.MAX_VALUE, min = Double.MAX_VALUE;
        int strongest = start;
        for (int i = start; i <= end; i++) {
            double v = in[i] ? Math.max(s[i], 0) : 0;
            region += v;
            if (v > max) { max = v; strongest = i; }
            min = Math.min(min, v);
        }
        r.fraction = region/total;
        r.strongestFrame = strongest;

        double apex = 0;
        for (double v : s) apex = Math.max(apex, v);

        if (positive(injectionUl) && positive(injectedMgPerMl) && positive(flowUlPerMin) && frameSeconds > 0) {
            double mass = injectionUl*injectedMgPerMl;                 // uL x mg/mL = ug
            double dV = flowUlPerMin/60.0*frameSeconds;                // uL per frame
            double perSignal = mass/(dV*total);                        // mg/mL per unit signal
            int frames = end - start + 1;
            r.injectedUg = mass;
            r.frameVolumeUl = dV;
            r.regionUg = mass*r.fraction;
            r.meanMgPerMl = r.regionUg/(frames*dV);
            r.minMgPerMl = min*perSignal;
            r.maxMgPerMl = max*perSignal;
            r.apexMgPerMl = apex*perSignal;
            r.dilution = injectedMgPerMl/r.meanMgPerMl;
        }
        return r;
    }

    private static boolean positive(Double v) { return v != null && v > 0 && Double.isFinite(v); }

    private static double[] bufferValues(double[] signal, int[] frames) {
        if (frames == null) return new double[0];
        return Arrays.stream(frames).filter(i -> i >= 0 && i < signal.length && Double.isFinite(signal[i]))
                .mapToDouble(i -> signal[i]).toArray();
    }

    private static double[] finite(double[] v) {
        return Arrays.stream(v).filter(Double::isFinite).toArray();
    }

    static double median(double[] v) {
        if (v.length == 0) return 0;
        double[] c = v.clone();
        Arrays.sort(c);
        int m = c.length/2;
        return c.length % 2 == 1 ? c[m] : 0.5*(c[m - 1] + c[m]);
    }

    static String num(Double v) {
        if (v == null) return "?";
        double a = Math.abs(v);
        String f = a >= 100 ? "%.0f" : a >= 10 ? "%.1f" : a >= 1 ? "%.2f" : "%.3f";
        return String.format(Locale.ROOT, f, v);
    }
}
