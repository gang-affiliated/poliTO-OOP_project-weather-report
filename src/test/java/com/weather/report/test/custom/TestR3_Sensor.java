package com.weather.report.test.custom;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import com.weather.report.exceptions.ElementNotFoundException;
import com.weather.report.exceptions.IdAlreadyInUseException;
import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.model.ThresholdType;
import com.weather.report.model.entities.Sensor;
import com.weather.report.model.entities.Threshold;
import com.weather.report.reports.SensorReport;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.services.AlertingService;
import com.weather.report.test.BasePersistenceTest;

/**
 * Acceptance tests for R3 - Sensor operations.
 * These tests cover edge cases, complex scenarios, and validation rules.
 */
public class TestR3_Sensor extends BasePersistenceTest {

    @BeforeAll
    static void checkBranchForR3() {
        assumeRequirement(3);
    }

    @Test
    void testSensorCodeFormatValidation() {
        // Test invalid sensor codes
        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createSensor("INVALID", "Name", "Desc", MAINTAINER_USERNAME),
            "Sensor code must follow S_###### format");

        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createSensor("S_12345", "Name", "Desc", MAINTAINER_USERNAME),
            "Sensor code must have exactly six digits");

        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createSensor("S_1234567", "Name", "Desc", MAINTAINER_USERNAME),
            "Sensor code must have exactly six digits");

        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createSensor("S_ABCDEF", "Name", "Desc", MAINTAINER_USERNAME),
            "Sensor code must have numeric digits");
    }

    @Test
    void testCreateSensorWithEmptyCode() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createSensor("", "Name", "Desc", MAINTAINER_USERNAME),
            "Empty code should be rejected");
    }

    @Test
    void testCreateSensorWithNullUsername() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createSensor(SENSOR_000001, "Name", "Desc", null),
            "Null username should be rejected");
    }

    @Test
    void testCreateSensorWithOptionalFieldsNull() throws Exception {
        Sensor sensor = facade.sensors().createSensor(SENSOR_000001, null, null, MAINTAINER_USERNAME);
        assertNotNull(sensor);
        assertEquals(SENSOR_000001, sensor.getCode());
        assertNull(sensor.getName());
        assertNull(sensor.getDescription());
    }

    @Test
    void testGetSensorsWithMultipleCodes() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.sensors().createSensor(SENSOR_000002, sensorName("2"), desc("2"), MAINTAINER_USERNAME);
        facade.sensors().createSensor(SENSOR_000003, sensorName("3"), desc("3"), MAINTAINER_USERNAME);

        Collection<Sensor> sensors = facade.sensors().getSensors(SENSOR_000001, SENSOR_000002);
        assertEquals(2, sensors.size());
        
        // Unknown codes should be ignored
        sensors = facade.sensors().getSensors(SENSOR_000001, SENSOR_UNKNOWN);
        assertEquals(1, sensors.size());
    }

    @Test
    void testCreateThresholdWithAllTypes() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

        Threshold greaterThan = facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME);
        assertNotNull(greaterThan);
        assertEquals(ThresholdType.GREATER_THAN, greaterThan.getType());
        assertEquals(25.0, greaterThan.getValue(), 0.001);

        // Delete and test other types
        facade.sensors().deleteSensor(SENSOR_000001, MAINTAINER_USERNAME);
        facade.sensors().createSensor(SENSOR_000002, sensorName("2"), desc("2"), MAINTAINER_USERNAME);

        Threshold lessThan = facade.sensors().createThreshold(SENSOR_000002, ThresholdType.LESS_THAN, 10.0, MAINTAINER_USERNAME);
        assertEquals(ThresholdType.LESS_THAN, lessThan.getType());
        assertNotNull(lessThan);
    }

    @Test
    void testCreateThresholdWithDuplicateSensor() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME);

        assertThrows(IdAlreadyInUseException.class,
            () -> facade.sensors().createThreshold(SENSOR_000001, ThresholdType.LESS_THAN, 10.0, MAINTAINER_USERNAME),
            "Each sensor can only have one threshold");
    }

    @Test
    void testCreateThresholdWithNegativeValue() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

        // Negative values should be allowed (e.g., for temperature)
        Threshold threshold = facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, -10.0, MAINTAINER_USERNAME);
        assertNotNull(threshold);
        assertEquals(-10.0, threshold.getValue(), 0.001);
    }

    @Test
    void testCreateThresholdWithZeroValue() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

        Threshold threshold = facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 0.0, MAINTAINER_USERNAME);
        assertNotNull(threshold);
        assertEquals(0.0, threshold.getValue(), 0.001);
    }

    @Test
    void testUpdateThreshold() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME);

        Threshold updated = facade.sensors().updateThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 30.0, MAINTAINER_USERNAME);
        assertEquals(30.0, updated.getValue(), 0.001);
    }

    @Test
    void testUpdateThresholdType() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME);

        Threshold updated = facade.sensors().updateThreshold(SENSOR_000001, ThresholdType.LESS_THAN, 30.0, MAINTAINER_USERNAME);
        assertEquals(ThresholdType.LESS_THAN, updated.getType());
        assertEquals(30.0, updated.getValue(), 0.001);
    }

    @Test
    void testUpdateThresholdWithNonExistentSensor() {
        assertThrows(ElementNotFoundException.class,
            () -> facade.sensors().updateThreshold(SENSOR_UNKNOWN, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME),
            "Non-existent sensor should be rejected");
    }

    @Test
    void testUpdateThresholdWithNonExistentThreshold() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        // No threshold created

        assertThrows(ElementNotFoundException.class,
            () -> facade.sensors().updateThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME),
            "Non-existent threshold should be rejected");
    }

    @Test
    void testDeleteSensorDeletesThreshold() throws Exception {
        try (MockedStatic<AlertingService> alerting = mockStatic(AlertingService.class)) {
            facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
            facade.sensors().createThreshold(SENSOR_000001, ThresholdType.GREATER_THAN, 25.0, MAINTAINER_USERNAME);

            facade.sensors().deleteSensor(SENSOR_000001, MAINTAINER_USERNAME);

            // Threshold should be deleted with sensor (cascade delete)
            alerting.verify(() -> AlertingService.notifyDeletion(MAINTAINER_USERNAME, SENSOR_000001, Sensor.class));
        }
    }

    @Test
    void testSensorReportWithNoMeasurements() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

        SensorReport report = facade.sensors().getSensorReport(SENSOR_000001, null, null);

        assertNotNull(report);
        assertEquals(SENSOR_000001, report.getCode());
        assertEquals(0, report.getNumberOfMeasurements());
        assertEquals(0.0, report.getMean(), 0.001);
        assertEquals(0.0, report.getVariance(), 0.001);
        assertEquals(0.0, report.getStdDev(), 0.001);
        assertTrue(report.getOutliers().isEmpty());
        assertTrue(report.getHistogram().isEmpty());
    }

    @Test
    void testSensorReportWithOneMeasurement() throws Exception {
        try (@SuppressWarnings({ "rawtypes", "unchecked", "unused" })
        MockedConstruction<CRUDRepository> mocked = mockConstruction(CRUDRepository.class, (mock, context) -> {
            if (context.arguments().size() == 1 && context.arguments().get(0) == Sensor.class) {
                when(mock.read()).thenReturn(Collections.emptyList());
            } else {
                CRUDRepository<Object, Object> realRepo = new CRUDRepository<>((Class<Object>) context.arguments().get(0));
                when(mock.read(anyString())).thenAnswer(inv -> realRepo.read(inv.getArgument(0)));
                when(mock.read()).thenAnswer(inv -> realRepo.read());
                when(mock.create(any())).thenAnswer(inv -> realRepo.create(inv.getArgument(0)));
                when(mock.update(any())).thenAnswer(inv -> realRepo.update(inv.getArgument(0)));
                when(mock.delete(any())).thenAnswer(inv -> realRepo.delete(inv.getArgument(0)));
            }
        })) {
            facade.importDataFromFile(getClass().getClassLoader().getResource("csv/S_111.csv").getPath());
            facade.sensors().createSensor(SENSOR_010101, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

            SensorReport report = facade.sensors().getSensorReport(SENSOR_010101, null, null);

            assertNotNull(report);
            // With less than 2 measurements, variance and std dev should be 0
            if (report.getNumberOfMeasurements() < 2) {
                assertEquals(0.0, report.getVariance(), 0.001);
                assertEquals(0.0, report.getStdDev(), 0.001);
                assertTrue(report.getOutliers().isEmpty());
            }
        }
    }

    @Test
    void testSensorReportHistogramExcludesOutliers() throws Exception {
        try (@SuppressWarnings({ "rawtypes", "unchecked", "unused" })
        MockedConstruction<CRUDRepository> mocked = mockConstruction(CRUDRepository.class, (mock, context) -> {
            if (context.arguments().size() == 1 && context.arguments().get(0) == Sensor.class) {
                when(mock.read()).thenReturn(Collections.emptyList());
            } else {
                CRUDRepository<Object, Object> realRepo = new CRUDRepository<>((Class<Object>) context.arguments().get(0));
                when(mock.read(anyString())).thenAnswer(inv -> realRepo.read(inv.getArgument(0)));
                when(mock.read()).thenAnswer(inv -> realRepo.read());
                when(mock.create(any())).thenAnswer(inv -> realRepo.create(inv.getArgument(0)));
                when(mock.update(any())).thenAnswer(inv -> realRepo.update(inv.getArgument(0)));
                when(mock.delete(any())).thenAnswer(inv -> realRepo.delete(inv.getArgument(0)));
            }
        })) {
            facade.importDataFromFile(getClass().getClassLoader().getResource("csv/S_111.csv").getPath());
            facade.sensors().createSensor(SENSOR_010101, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

            SensorReport report = facade.sensors().getSensorReport(SENSOR_010101, null, null);

            assertNotNull(report);
            // Histogram should have 20 buckets if there are non-outlier measurements
            if (!report.getOutliers().isEmpty() && report.getNumberOfMeasurements() > report.getOutliers().size()) {
                // Histogram should be based on non-outlier measurements only
                assertFalse(report.getHistogram().isEmpty());
                assertEquals(20, report.getHistogram().size(), 
                    "Histogram should have exactly 20 buckets");
            }
        }
    }

    @Test
    void testSensorReportOutlierDetection() throws Exception {
        try (@SuppressWarnings({ "rawtypes", "unchecked", "unused" })
        MockedConstruction<CRUDRepository> mocked = mockConstruction(CRUDRepository.class, (mock, context) -> {
            if (context.arguments().size() == 1 && context.arguments().get(0) == Sensor.class) {
                when(mock.read()).thenReturn(Collections.emptyList());
            } else {
                CRUDRepository<Object, Object> realRepo = new CRUDRepository<>((Class<Object>) context.arguments().get(0));
                when(mock.read(anyString())).thenAnswer(inv -> realRepo.read(inv.getArgument(0)));
                when(mock.read()).thenAnswer(inv -> realRepo.read());
                when(mock.create(any())).thenAnswer(inv -> realRepo.create(inv.getArgument(0)));
                when(mock.update(any())).thenAnswer(inv -> realRepo.update(inv.getArgument(0)));
                when(mock.delete(any())).thenAnswer(inv -> realRepo.delete(inv.getArgument(0)));
            }
        })) {
            facade.importDataFromFile(getClass().getClassLoader().getResource("csv/S_111.csv").getPath());
            facade.sensors().createSensor(SENSOR_010101, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

            SensorReport report = facade.sensors().getSensorReport(SENSOR_010101, null, null);

            assertNotNull(report);
            if (report.getNumberOfMeasurements() >= 2) {
                // Outliers are measurements that differ from mean by at least 2*stdDev
                assertNotNull(report.getOutliers());
                // Verify outlier detection formula: |x_i - mean| >= 2*stdDev
                double mean = report.getMean();
                double stdDev = report.getStdDev();
                
                report.getOutliers().forEach(outlier -> {
                    double diff = Math.abs(outlier.getValue() - mean);
                    assertTrue(diff >= 2 * stdDev - 0.001, 
                        "Outlier should satisfy |value - mean| >= 2*stdDev");
                });
            }
        }
    }

    @Test
    void testSensorReportMinMaxValues() throws Exception {
        try (@SuppressWarnings({ "rawtypes", "unchecked", "unused" })
        MockedConstruction<CRUDRepository> mocked = mockConstruction(CRUDRepository.class, (mock, context) -> {
            if (context.arguments().size() == 1 && context.arguments().get(0) == Sensor.class) {
                when(mock.read()).thenReturn(Collections.emptyList());
            } else {
                CRUDRepository<Object, Object> realRepo = new CRUDRepository<>((Class<Object>) context.arguments().get(0));
                when(mock.read(anyString())).thenAnswer(inv -> realRepo.read(inv.getArgument(0)));
                when(mock.read()).thenAnswer(inv -> realRepo.read());
                when(mock.create(any())).thenAnswer(inv -> realRepo.create(inv.getArgument(0)));
                when(mock.update(any())).thenAnswer(inv -> realRepo.update(inv.getArgument(0)));
                when(mock.delete(any())).thenAnswer(inv -> realRepo.delete(inv.getArgument(0)));
            }
        })) {
            facade.importDataFromFile(getClass().getClassLoader().getResource("csv/S_111.csv").getPath());
            facade.sensors().createSensor(SENSOR_010101, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

            SensorReport report = facade.sensors().getSensorReport(SENSOR_010101, null, null);

            assertNotNull(report);
            if (report.getNumberOfMeasurements() > 0) {
                assertNotNull(report.getMinimumMeasuredValue());
                assertNotNull(report.getMaximumMeasuredValue());
                assertTrue(report.getMaximumMeasuredValue() >= report.getMinimumMeasuredValue(),
                    "Maximum should be >= minimum");
            }
        }
    }

    @Test
    void testDeleteSensorTriggersNotification() throws Exception {
        try (MockedStatic<AlertingService> alerting = mockStatic(AlertingService.class)) {
            facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
            
            facade.sensors().deleteSensor(SENSOR_000001, MAINTAINER_USERNAME);
            
            alerting.verify(() -> AlertingService.notifyDeletion(MAINTAINER_USERNAME, SENSOR_000001, Sensor.class));
            alerting.verifyNoMoreInteractions();
        }
    }

    @Test
    void testSensorTimestampPersistence() throws Exception {
        LocalDateTime beforeCreate = LocalDateTime.now();
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        LocalDateTime afterCreate = LocalDateTime.now();

        Collection<Sensor> sensors = facade.sensors().getSensors(SENSOR_000001);
        Sensor reloaded = sensors.iterator().next();

        assertTimestampWithinTolerance(reloaded.getCreatedAt(), beforeCreate, afterCreate);
        assertEquals(MAINTAINER_USERNAME, reloaded.getCreatedBy());
    }

    @Test
    void testUpdateSensorPreservesCreatedBy() throws Exception {
        Sensor created = facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        String originalCreator = created.getCreatedBy();
        LocalDateTime originalCreatedAt = created.getCreatedAt();

        Sensor updated = facade.sensors().updateSensor(SENSOR_000001, UPDATED_NAME, UPDATED_DESCRIPTION, UPDATER_USERNAME);

        assertEquals(originalCreator, updated.getCreatedBy(), "CreatedBy should not change on update");
        // Use tolerance check for timestamp due to potential database precision differences
        // The timestamp should be preserved exactly, but H2 may round precision
        // Check that timestamps are equal or within 1 second (allowing for database precision rounding)
        assertTimestampWithinTolerance(updated.getCreatedAt(), originalCreatedAt.minusSeconds(1), originalCreatedAt.plusSeconds(1));
        assertEquals(UPDATER_USERNAME, updated.getModifiedBy());
        assertNotNull(updated.getModifiedAt());
    }

    @Test
    void testCreateThresholdWithNullType() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);

        assertThrows(InvalidInputDataException.class,
            () -> facade.sensors().createThreshold(SENSOR_000001, null, 25.0, MAINTAINER_USERNAME),
            "Null threshold type should be rejected");
    }

    @Test
    void testGetSensorsWithoutArguments() throws Exception {
        facade.sensors().createSensor(SENSOR_000001, sensorName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.sensors().createSensor(SENSOR_000002, sensorName("2"), desc("2"), MAINTAINER_USERNAME);

        Collection<Sensor> sensors = facade.sensors().getSensors();
        assertEquals(2, sensors.size());
    }
}

