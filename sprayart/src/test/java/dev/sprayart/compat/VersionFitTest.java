package dev.sprayart.compat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sprayart.BuildInfo;
import org.junit.jupiter.api.Test;

/** Which versions of Luminel the integration is entered with. */
final class VersionFitTest {
    @Test
    void theBuildKnowsItsLuminel() {
        assertTrue(VersionFit.fits(BuildInfo.oldestLuminel(), "1.6.0"), BuildInfo.oldestLuminel());
    }

    @Test
    void laterVersionsOfTheSameMajorFit() {
        assertTrue(VersionFit.fits("1.0.0", "1.0.0"));
        assertTrue(VersionFit.fits("1.0.0", "1.6.0+26.4-neoforge"));
    }

    @Test
    void otherVersionsAreLeftBe() {
        assertFalse(VersionFit.fits("1.0.0", "2.0.0"));
        assertFalse(VersionFit.fits("1.0.0", "0.9.0"));
        assertFalse(VersionFit.fits("1.0.0", "1.0.0-alpha.3"));
        assertFalse(VersionFit.fits("1.0.0", "unknown"));
    }
}
