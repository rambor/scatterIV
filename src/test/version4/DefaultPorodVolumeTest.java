package version4;

import FileManager.FileObject;
import org.jfree.data.xy.XYSeries;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import version4.tableModels.ResultsModel;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.*;

/** The reported Porod volume is the real-space (P(r)) one when it exists, else the reciprocal-space one. */
public class DefaultPorodVolumeTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static Dataset dataset(boolean guinier) {
        XYSeries d = new XYSeries("d", false, false), e = new XYSeries("e", false, false);
        for (int i = 0; i < 300; i++) {
            double q = 0.008 + i*0.001, x = q*20, f = 3*(Math.sin(x) - x*Math.cos(x))/(x*x*x);
            double iq = 1000*f*f + 1e-3;
            d.add(q, iq);
            e.add(q, 0.01*iq + 1e-4);
        }
        return new Dataset(d, e, "sphere", 0, guinier);
    }

    @Test
    public void realSpaceVolumeWinsWhenPresent() {
        Dataset ds = dataset(false);
        assertEquals(0, ds.getDefaultPorodVolume());
        assertEquals("NOT DETERMINED", ds.getDefaultPorodVolumeSource());
        ds.setPorodVolume(41000);
        assertEquals(41000, ds.getDefaultPorodVolume());
        assertEquals("RECIPROCAL SPACE", ds.getDefaultPorodVolumeSource());
        ds.setPorodVolumeReal(38500);
        assertEquals(38500, ds.getDefaultPorodVolume());
        assertEquals("REAL SPACE", ds.getDefaultPorodVolumeSource());
        assertEquals("the reciprocal value is still kept", 41000, ds.getPorodVolume());
    }

    @Test
    public void resultsTableBoldsTheReportedValue() {
        String reci = ResultsModel.twoLines(41000, 38500, true);
        String real = ResultsModel.twoLines(41000, 38500, false);
        assertTrue(reci.indexOf("<b>") < reci.indexOf("</p><p>"));      // bold on the top (reciprocal) line
        assertTrue(real.indexOf("<b>") > real.indexOf("</p><p>"));      // bold on the bottom (real-space) line
    }

    @Test
    public void headerVolumeIsTheRealSpaceOneWithBothListed() throws Exception {
        Dataset ds = dataset(true);
        assertTrue("needs a Guinier fit for the header block", ds.getGuinierIzero() > 0);
        ds.setPorodVolume(41000);
        ds.setPorodVolumeReal(38500);
        File dir = tmp.newFolder();
        new FileObject(dir, "test").writeSAXSFile("out", ds);
        String text = new String(Files.readAllBytes(new File(dir, "out.dat").toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("VOLUME : 38500 (Angstroms^3)"));
        assertTrue(text.contains("VOLUME SOURCE : REAL SPACE (UPPER LIMIT)"));
        assertTrue(text.contains("RECI VOLUME : 41000 (Angstroms^3)"));
        assertTrue(text.contains("REAL VOLUME : 38500 (Angstroms^3)"));
    }

    @Test
    public void headerFallsBackToReciprocalSpace() throws Exception {
        Dataset ds = dataset(true);
        ds.setPorodVolume(41000);
        File dir = tmp.newFolder();
        new FileObject(dir, "test").writeSAXSFile("out", ds);
        String text = new String(Files.readAllBytes(new File(dir, "out.dat").toPath()), StandardCharsets.UTF_8);
        assertTrue(text.contains("VOLUME : 41000 (Angstroms^3)"));
        assertTrue(text.contains("VOLUME SOURCE : RECIPROCAL SPACE (UPPER LIMIT)"));
        assertFalse(text.contains("REAL VOLUME :"));
    }
}
