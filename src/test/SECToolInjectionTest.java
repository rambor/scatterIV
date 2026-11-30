import org.junit.Test;
import version4.sasCIF.SampleRecord;

import javax.swing.JTextField;

import static org.junit.Assert.*;

/** the injected volume and concentration fields of the SEC panel */
public class SECToolInjectionTest {

    @Test
    public void fieldsParseOnlyPositiveNumbers() {
        assertNull(SECTool.parsePositive(new JTextField("  ")));
        assertEquals(50.0, SECTool.parsePositive(new JTextField(" 50 ")), 0);
        assertEquals(2.5, SECTool.parsePositive(new JTextField("2.5")), 0);
        assertTrue(SECTool.parsePositive(new JTextField("0")).isNaN());
        assertTrue(SECTool.parsePositive(new JTextField("-3")).isNaN());
        assertTrue(SECTool.parsePositive(new JTextField("5 mg")).isNaN());
    }

    @Test
    public void summaryGivesTheInjectedMass() {
        assertEquals("Injected 50 µL of 5 mg/mL = 250 µg", SECTool.injectionSummary(50.0, 5.0));
        assertEquals("Injected 45 µL of 2.2 mg/mL = 99 µg", SECTool.injectionSummary(45.0, 2.2));
        assertEquals("Injected 50 µL; concentration not given", SECTool.injectionSummary(50.0, null));
        assertEquals("Injected volume and concentration not given", SECTool.injectionSummary(null, Double.NaN));
    }

    @Test
    public void injectionIsKeptInTheSampleRecord() {
        SampleRecord r = new SampleRecord();
        r.concentration.injectionVolumeUl = 50.0;
        r.concentration.injected = new SampleRecord.Measurement();
        r.concentration.injected.concentrationMgPerMl = 5.0;
        SampleRecord copy = SampleRecord.copyOf(r);
        assertEquals(50.0, copy.concentration.injectionVolumeUl, 0);
        assertEquals(5.0, copy.concentration.injected.concentrationMgPerMl, 0);
    }

    @Test
    public void defaultsAreTheB21Run() {
        assertEquals(31, version4.SEC.SecRunDefaults.INJECTION_VOLUME_UL, 0);
        assertEquals(7, version4.SEC.SecRunDefaults.INJECTED_MG_PER_ML, 0);
        assertEquals(180, version4.SEC.SecRunDefaults.FLOW_RATE_UL_PER_MIN, 0);
        assertNotNull(version4.SEC.SecRunDefaults.column(version4.SEC.SecRunDefaults.COLUMN));
        assertTrue(version4.SEC.SecRunDefaults.isDefaultInjectionVolume(31.0));
        assertFalse(version4.SEC.SecRunDefaults.isDefaultInjectionVolume(30.0));
        assertFalse(version4.SEC.SecRunDefaults.isDefaultInjectionVolume(null));
    }

    @Test
    public void listedColumnsAreFoundByName() {
        assertEquals("KW-402.5", version4.SEC.SecRunDefaults.column("kw-402.5").name);
        assertEquals("S-200", version4.SEC.SecRunDefaults.column("S 200").name);
        assertNull(version4.SEC.SecRunDefaults.column("Superose 6"));
        SampleRecord.Column c = version4.SEC.SecRunDefaults.column("KW-403").toRecord();
        assertEquals("Shodex KW-403-4F, 4.6 x 300 mm", c.toString());
        assertEquals(4.99, c.volumeMl, 0);
    }

    @Test
    public void flowRateIsKeptAndReported() {
        SampleRecord r = new SampleRecord();
        r.concentration.column = version4.SEC.SecRunDefaults.column("S-75").toRecord();
        r.concentration.column.flowRateUlPerMin = 180.0;
        SampleRecord copy = SampleRecord.copyOf(r);
        assertEquals(180.0, copy.concentration.column.flowRateUlPerMin, 0);
        assertEquals("S-75", copy.concentration.column.name);
    }
}
