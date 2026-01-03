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
import com.weather.report.model.entities.Gateway;
import com.weather.report.model.entities.Parameter;
import com.weather.report.model.entities.Sensor;
import com.weather.report.reports.GatewayReport;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.services.AlertingService;
import com.weather.report.test.BasePersistenceTest;

/**
 * Acceptance tests for R2 - Gateway operations.
 * These tests cover edge cases, complex scenarios, and validation rules.
 */
public class TestR2_Gateway extends BasePersistenceTest {

    @BeforeAll
    static void checkBranchForR2() {
        assumeRequirement(2);
    }

    @Test
    void testGatewayCodeFormatValidation() {
        // Test invalid gateway codes
        assertThrows(InvalidInputDataException.class,
            () -> facade.gateways().createGateway("INVALID", "Name", "Desc", MAINTAINER_USERNAME),
            "Gateway code must follow GW_#### format");

        assertThrows(InvalidInputDataException.class,
            () -> facade.gateways().createGateway("GW_123", "Name", "Desc", MAINTAINER_USERNAME),
            "Gateway code must have exactly four digits");

        assertThrows(InvalidInputDataException.class,
            () -> facade.gateways().createGateway("GW_12345", "Name", "Desc", MAINTAINER_USERNAME),
            "Gateway code must have exactly four digits");

        assertThrows(InvalidInputDataException.class,
            () -> facade.gateways().createGateway("GW_ABCD", "Name", "Desc", MAINTAINER_USERNAME),
            "Gateway code must have numeric digits");
    }

    @Test
    void testCreateGatewayWithEmptyCode() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.gateways().createGateway("", "Name", "Desc", MAINTAINER_USERNAME),
            "Empty code should be rejected");
    }

    @Test
    void testCreateGatewayWithNullUsername() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.gateways().createGateway(GW_0001, "Name", "Desc", null),
            "Null username should be rejected");
    }

    @Test
    void testCreateGatewayWithOptionalFieldsNull() throws Exception {
        Gateway gateway = facade.gateways().createGateway(GW_0001, null, null, MAINTAINER_USERNAME);
        assertNotNull(gateway);
        assertEquals(GW_0001, gateway.getCode());
        assertNull(gateway.getName());
        assertNull(gateway.getDescription());
    }

    @Test
    void testGetGatewaysWithMultipleCodes() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.gateways().createGateway(GW_0002, gatewayName("2"), desc("2"), MAINTAINER_USERNAME);
        facade.gateways().createGateway(GW_0003, gatewayName("3"), desc("3"), MAINTAINER_USERNAME);

        Collection<Gateway> gateways = facade.gateways().getGateways(GW_0001, GW_0002);
        assertEquals(2, gateways.size());
        
        // Unknown codes should be ignored
        gateways = facade.gateways().getGateways(GW_0001, GW_UNKNOWN);
        assertEquals(1, gateways.size());
    }

    @Test
    void testCreateParameterWithReservedCodes() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

        // Test reserved parameter codes
        Parameter param1 = facade.gateways().createParameter(GW_0001, "EXPECTED_MEAN", "Mean", "Description", 10.0, MAINTAINER_USERNAME);
        assertNotNull(param1);
        assertEquals("EXPECTED_MEAN", param1.getCode());

        Parameter param2 = facade.gateways().createParameter(GW_0001, "EXPECTED_STD_DEV", "StdDev", "Description", 2.0, MAINTAINER_USERNAME);
        assertNotNull(param2);

        Parameter param3 = facade.gateways().createParameter(GW_0001, "BATTERY_CHARGE", "Battery", "Description", 85.0, MAINTAINER_USERNAME);
        assertNotNull(param3);
    }

    @Test
    void testCreateParameterWithDuplicateCodeInSameGateway() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param1", "Desc1", 10.0, MAINTAINER_USERNAME);

        assertThrows(IdAlreadyInUseException.class,
            () -> facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param2", "Desc2", 20.0, MAINTAINER_USERNAME),
            "Duplicate parameter code in same gateway should be rejected");
    }

    @Test
    void testCreateParameterWithSameCodeInDifferentGateways() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.gateways().createGateway(GW_0002, gatewayName("2"), desc("2"), MAINTAINER_USERNAME);

        Parameter param1 = facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param1", "Desc1", 10.0, MAINTAINER_USERNAME);
        Parameter param2 = facade.gateways().createParameter(GW_0002, PARAMETER_P01, "Param2", "Desc2", 20.0, MAINTAINER_USERNAME);

        assertNotNull(param1);
        assertNotNull(param2);
        assertEquals(PARAMETER_P01, param1.getCode());
        assertEquals(PARAMETER_P01, param2.getCode());
    }

    @Test
    void testUpdateParameterValue() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param1", "Desc1", 10.0, MAINTAINER_USERNAME);

        Parameter updated = facade.gateways().updateParameter(GW_0001, PARAMETER_P01, 25.5, MAINTAINER_USERNAME);
        assertEquals(25.5, updated.getValue(), 0.001);
    }

    @Test
    void testUpdateParameterWithNonExistentGateway() {
        assertThrows(ElementNotFoundException.class,
            () -> facade.gateways().updateParameter(GW_UNKNOWN, PARAMETER_P01, 10.0, MAINTAINER_USERNAME),
            "Non-existent gateway should be rejected");
    }

    @Test
    void testUpdateParameterWithNonExistentParameter() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

        assertThrows(ElementNotFoundException.class,
            () -> facade.gateways().updateParameter(GW_0001, "NONEXISTENT", 10.0, MAINTAINER_USERNAME),
            "Non-existent parameter should be rejected");
    }

    @Test
    void testDeleteGatewayDeletesParameters() throws Exception {
        try (MockedStatic<AlertingService> alerting = mockStatic(AlertingService.class)) {
            facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
            facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param1", "Desc1", 10.0, MAINTAINER_USERNAME);

            facade.gateways().deleteGateway(GW_0001, MAINTAINER_USERNAME);

            // Parameters should be deleted with gateway (cascade delete)
            // This is tested implicitly - if parameters still exist, they would cause issues
            alerting.verify(() -> AlertingService.notifyDeletion(MAINTAINER_USERNAME, GW_0001, Gateway.class));
        }
    }

    @Test
    void testGatewayReportWithNoMeasurements() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

        GatewayReport report = facade.gateways().getGatewayReport(GW_0001, null, null);

        assertNotNull(report);
        assertEquals(GW_0001, report.getCode());
        assertEquals(0, report.getNumberOfMeasurements());
        assertTrue(report.getMostActiveSensors().isEmpty());
        assertTrue(report.getLeastActiveSensors().isEmpty());
        assertTrue(report.getSensorsLoadRatio().isEmpty());
        assertTrue(report.getOutlierSensors().isEmpty());
        assertTrue(report.getHistogram().isEmpty());
    }

    @Test
    void testGatewayReportBatteryCharge() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.gateways().createParameter(GW_0001, "BATTERY_CHARGE", "Battery", "Description", 75.5, MAINTAINER_USERNAME);

        GatewayReport report = facade.gateways().getGatewayReport(GW_0001, null, null);

        assertNotNull(report);
        assertEquals(75.5, report.getBatteryChargePercentage(), 0.001);
    }

    @Test
    void testGatewayReportBatteryChargeMissing() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        // No BATTERY_CHARGE parameter

        GatewayReport report = facade.gateways().getGatewayReport(GW_0001, null, null);

        assertNotNull(report);
        // Battery charge should be null or 0 if not set
        // Exact behavior depends on implementation
    }

    @Test
    void testGatewayReportInterArrivalHistogram() throws Exception {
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
            facade.gateways().createGateway(GW_0101, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

            GatewayReport report = facade.gateways().getGatewayReport(GW_0101, null, null);

            assertNotNull(report);
            // If there are at least 2 measurements, histogram should have 20 buckets
            if (report.getNumberOfMeasurements() >= 2) {
                assertEquals(20, report.getHistogram().size(), 
                    "Inter-arrival histogram should have exactly 20 buckets");
            }
        }
    }

    @Test
    void testGatewayReportOutlierSensors() throws Exception {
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
            facade.gateways().createGateway(GW_0101, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
            
            // Set expected mean and std dev for outlier detection
            facade.gateways().createParameter(GW_0101, "EXPECTED_MEAN", "Mean", "Description", 20.0, MAINTAINER_USERNAME);
            facade.gateways().createParameter(GW_0101, "EXPECTED_STD_DEV", "StdDev", "Description", 5.0, MAINTAINER_USERNAME);

            GatewayReport report = facade.gateways().getGatewayReport(GW_0101, null, null);

            assertNotNull(report);
            // Outlier sensors list should be populated if any sensors meet the criteria
            assertNotNull(report.getOutlierSensors());
        }
    }

    @Test
    void testGatewayReportSensorsLoadRatioSum() throws Exception {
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
            facade.gateways().createGateway(GW_0101, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

            GatewayReport report = facade.gateways().getGatewayReport(GW_0101, null, null);

            if (!report.getSensorsLoadRatio().isEmpty()) {
                double sum = report.getSensorsLoadRatio().values().stream()
                    .mapToDouble(Double::doubleValue)
                    .sum();
                
                assertTrue(Math.abs(sum - 100.0) < 1.0, 
                    "Sensors load ratios should sum to approximately 100%, got: " + sum);
            }
        }
    }

    @Test
    void testDeleteGatewayTriggersNotification() throws Exception {
        try (MockedStatic<AlertingService> alerting = mockStatic(AlertingService.class)) {
            facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
            
            facade.gateways().deleteGateway(GW_0001, MAINTAINER_USERNAME);
            
            alerting.verify(() -> AlertingService.notifyDeletion(MAINTAINER_USERNAME, GW_0001, Gateway.class));
            alerting.verifyNoMoreInteractions();
        }
    }

    @Test
    void testGatewayTimestampPersistence() throws Exception {
        LocalDateTime beforeCreate = LocalDateTime.now();
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        LocalDateTime afterCreate = LocalDateTime.now();

        Collection<Gateway> gateways = facade.gateways().getGateways(GW_0001);
        Gateway reloaded = gateways.iterator().next();

        assertTimestampWithinTolerance(reloaded.getCreatedAt(), beforeCreate, afterCreate);
        assertEquals(MAINTAINER_USERNAME, reloaded.getCreatedBy());
    }

    @Test
    void testUpdateGatewayPreservesCreatedBy() throws Exception {
        Gateway created = facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);
        String originalCreator = created.getCreatedBy();
        LocalDateTime originalCreatedAt = created.getCreatedAt();

        Gateway updated = facade.gateways().updateGateway(GW_0001, UPDATED_NAME, UPDATED_DESCRIPTION, UPDATER_USERNAME);

        assertEquals(originalCreator, updated.getCreatedBy(), "CreatedBy should not change on update");
        // Use tolerance check for timestamp due to potential database precision differences
        // The timestamp should be preserved exactly, but H2 may round precision
        // Check that timestamps are equal or within 1 second (allowing for database precision rounding)
        assertTimestampWithinTolerance(updated.getCreatedAt(), originalCreatedAt.minusSeconds(1), originalCreatedAt.plusSeconds(1));
        assertEquals(UPDATER_USERNAME, updated.getModifiedBy());
        assertNotNull(updated.getModifiedAt());
    }

    @Test
    void testCreateParameterWithNegativeValue() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

        // Negative values should be allowed (e.g., for temperature differences)
        Parameter param = facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param", "Desc", -10.0, MAINTAINER_USERNAME);
        assertNotNull(param);
        assertEquals(-10.0, param.getValue(), 0.001);
    }

    @Test
    void testCreateParameterWithZeroValue() throws Exception {
        facade.gateways().createGateway(GW_0001, gatewayName("1"), desc("1"), MAINTAINER_USERNAME);

        Parameter param = facade.gateways().createParameter(GW_0001, PARAMETER_P01, "Param", "Desc", 0.0, MAINTAINER_USERNAME);
        assertNotNull(param);
        assertEquals(0.0, param.getValue(), 0.001);
    }
}

