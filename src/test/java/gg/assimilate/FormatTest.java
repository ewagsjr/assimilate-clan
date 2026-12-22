package gg.assimilate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FormatTest {
    @Test
    public void gpIsRoundedToOneDecimal() {
        assertEquals("380M", Format.gp(380_000_000));
        assertEquals("14.2M", Format.gp(14_200_000));
        assertEquals("950K", Format.gp(950_000));
        assertEquals("999", Format.gp(999));
    }

    @Test
    public void settingsAreShownExactly() {
        assertEquals("0", Format.exactGp(0));
        assertEquals("999", Format.exactGp(999));
        assertEquals("12.345K", Format.exactGp(12_345));
        assertEquals("1M", Format.exactGp(1_000_000));
        assertEquals("1.234567M", Format.exactGp(1_234_567));
        assertEquals("2147.483647M", Format.exactGp(Integer.MAX_VALUE));
    }

    @Test
    public void titleCaseKeepsMinorWordsLower() {
        assertEquals("Tome of the Moon", Format.titleCase("tome OF the moon"));
        assertEquals("The Queen's Ring", Format.titleCase("the queen's ring"));
    }

    @Test
    public void timeLeftRoundsUp() {
        assertEquals("1m", Format.timeLeft(1));
        assertEquals("1h 0m", Format.timeLeft(3_600));
        assertEquals("1d 5h", Format.timeLeft(104_400));
    }
}
