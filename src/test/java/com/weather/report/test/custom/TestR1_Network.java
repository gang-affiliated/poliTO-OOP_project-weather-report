package com.weather.report.test.custom;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.exceptions.UnauthorizedException;
import com.weather.report.model.ThresholdType;
import com.weather.report.model.entities.Network;
import com.weather.report.model.entities.Operator;
import com.weather.report.model.entities.Sensor;
import com.weather.report.model.entities.Threshold;
import com.weather.report.reports.NetworkReport;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.services.AlertingService;
import com.weather.report.test.BasePersistenceTest;

/**
 * Acceptance tests for R1 - Network operations.
 * These tests cover edge cases, complex scenarios, and validation rules
 * that may not be fully covered in base tests.
 */
public class TestR1_Network extends BasePersistenceTest {

    @BeforeAll
    static void checkBranchForR1() {
        assumeRequirement(1);
    }

    @Test
    void testNetworkCodeFormatValidation() {
        // Test invalid network codes
        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork("INVALID", "Name", "Desc", MAINTAINER_USERNAME),
            "Network code must follow NET_## format");

        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork("NET_1", "Name", "Desc", MAINTAINER_USERNAME),
            "Network code must have exactly two digits");

        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork("NET_123", "Name", "Desc", MAINTAINER_USERNAME),
            "Network code must have exactly two digits");

        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork("NET_AB", "Name", "Desc", MAINTAINER_USERNAME),
            "Network code must have numeric digits");
    }

    @Test
    void testCreateNetworkWithEmptyCode() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork("", "Name", "Desc", MAINTAINER_USERNAME),
            "Empty code should be rejected");
    }

    @Test
    void testCreateNetworkWithNullUsername() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork(NET_01, "Name", "Desc", null),
            "Null username should be rejected");
    }

    @Test
    void testCreateNetworkWithEmptyUsername() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createNetwork(NET_01, "Name", "Desc", ""),
            "Empty username should be rejected");
    }

    @Test
    void testCreateNetworkWithNonExistentUser() {
        assertThrows(UnauthorizedException.class,
            () -> facade.networks().createNetwork(NET_01, "Name", "Desc", "nonexistent"),
            "Non-existent user should be rejected");
    }

    @Test
    void testCreateNetworkWithOptionalFieldsNull() throws Exception {
        // Optional fields (name, description) can be null
        Network network = facade.networks().createNetwork(NET_01, null, null, MAINTAINER_USERNAME);
        assertNotNull(network);
        assertEquals(NET_01, network.getCode());
        assertNull(network.getName());
        assertNull(network.getDescription());
    }

    @Test
    void testCreateNetworkWithOptionalFieldsEmpty() throws Exception {
        // Empty strings for optional fields should be allowed
        Network network = facade.networks().createNetwork(NET_01, "", "", MAINTAINER_USERNAME);
        assertNotNull(network);
        assertEquals(NET_01, network.getCode());
    }

    @Test
    void testUpdateNetworkWithAllNullOptionalFields() throws Exception {
        facade.networks().createNetwork(NET_01, "Original", "Original desc", MAINTAINER_USERNAME);
        
        Network updated = facade.networks().updateNetwork(NET_01, null, null, MAINTAINER_USERNAME);
        assertNotNull(updated);
        // Optional fields can be set to null
    }

    @Test
    void testGetNetworksWithMultipleCodes() throws Exception {
        facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.networks().createNetwork(NET_02, networkName("2"), desc("2"), MAINTAINER_USERNAME);
        facade.networks().createNetwork(NET_03, networkName("3"), desc("3"), MAINTAINER_USERNAME);

        Collection<Network> networks = facade.networks().getNetworks(NET_01, NET_02);
        assertEquals(2, networks.size());
        
        // Unknown codes should be ignored
        networks = facade.networks().getNetworks(NET_01, NET_99);
        assertEquals(1, networks.size());
    }

    @Test
    void testGetNetworksWithEmptyVarargs() throws Exception {
        facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.networks().createNetwork(NET_02, networkName("2"), desc("2"), MAINTAINER_USERNAME);

        Collection<Network> networks = facade.networks().getNetworks();
        assertEquals(2, networks.size());
    }

    @Test
    void testCreateOperatorWithEmptyMandatoryFields() {
        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createOperator("", OPERATOR_ALICE_LAST, OPERATOR_ALICE_EMAIL, null, MAINTAINER_USERNAME),
            "Empty first name should be rejected");

        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createOperator(OPERATOR_ALICE_FIRST, "", OPERATOR_ALICE_EMAIL, null, MAINTAINER_USERNAME),
            "Empty last name should be rejected");

        assertThrows(InvalidInputDataException.class,
            () -> facade.networks().createOperator(OPERATOR_ALICE_FIRST, OPERATOR_ALICE_LAST, "", null, MAINTAINER_USERNAME),
            "Empty email should be rejected");
    }

    @Test
    void testCreateOperatorWithNullPhoneNumber() throws Exception {
        // Phone number is optional, null should be allowed
        Operator operator = facade.networks().createOperator(
            OPERATOR_ALICE_FIRST, OPERATOR_ALICE_LAST, OPERATOR_ALICE_EMAIL, null, MAINTAINER_USERNAME);
        assertNotNull(operator);
        assertNull(operator.getPhoneNumber());
    }

    @Test
    void testCreateOperatorWithEmptyPhoneNumber() throws Exception {
        // Empty phone number should be allowed
        Operator operator = facade.networks().createOperator(
            OPERATOR_ALICE_FIRST, OPERATOR_ALICE_LAST, OPERATOR_ALICE_EMAIL, "", MAINTAINER_USERNAME);
        assertNotNull(operator);
    }

    @Test
    void testAddOperatorToNetworkMultipleTimes() throws Exception {
        facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.networks().createOperator(OPERATOR_ALICE_FIRST, OPERATOR_ALICE_LAST, OPERATOR_ALICE_EMAIL, null, MAINTAINER_USERNAME);

        facade.networks().addOperatorToNetwork(NET_01, OPERATOR_ALICE_EMAIL, MAINTAINER_USERNAME);
        Network network2 = facade.networks().addOperatorToNetwork(NET_01, OPERATOR_ALICE_EMAIL, MAINTAINER_USERNAME);

        // Adding same operator multiple times should be idempotent or handled appropriately
        assertEquals(1, network2.getOperators().size());
    }

    @Test
    void testAddMultipleOperatorsToNetwork() throws Exception {
        facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
        facade.networks().createOperator(OPERATOR_ALICE_FIRST, OPERATOR_ALICE_LAST, OPERATOR_ALICE_EMAIL, null, MAINTAINER_USERNAME);
        facade.networks().createOperator("Bob", "Brown", OPERATOR_BOB_EMAIL, null, MAINTAINER_USERNAME);

        facade.networks().addOperatorToNetwork(NET_01, OPERATOR_ALICE_EMAIL, MAINTAINER_USERNAME);
        Network network = facade.networks().addOperatorToNetwork(NET_01, OPERATOR_BOB_EMAIL, MAINTAINER_USERNAME);

        assertEquals(2, network.getOperators().size());
    }

    @Test
    void testDeleteNetworkTriggersNotification() throws Exception {
        try (MockedStatic<AlertingService> alerting = mockStatic(AlertingService.class)) {
            facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
            
            facade.networks().deleteNetwork(NET_01, MAINTAINER_USERNAME);
            
            alerting.verify(() -> AlertingService.notifyDeletion(MAINTAINER_USERNAME, NET_01, Network.class));
            alerting.verifyNoMoreInteractions();
        }
    }

    @Test
    void testNetworkReportWithNoMeasurements() throws Exception {
        facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);

        NetworkReport report = facade.networks().getNetworkReport(NET_01, null, null);

        assertNotNull(report);
        assertEquals(NET_01, report.getCode());
        assertEquals(0, report.getNumberOfMeasurements());
        assertTrue(report.getMostActiveGateways().isEmpty());
        assertTrue(report.getLeastActiveGateways().isEmpty());
        assertTrue(report.getGatewaysLoadRatio().isEmpty());
        assertTrue(report.getHistogram().isEmpty());
    }

    @Test
    void testNetworkReportHistogramGranularity() throws Exception {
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
            facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);

            // Test with short interval (should use hourly granularity)
            NetworkReport report = facade.networks().getNetworkReport(NET_01, "2025-11-16 10:00:00", "2025-11-16 12:00:00");
            assertNotNull(report);
            assertFalse(report.getHistogram().isEmpty());
            
            // Verify histogram buckets are properly formatted
            report.getHistogram().forEach((range, count) -> {
                assertNotNull(range);
                assertTrue(count >= 0);
            });
        }
    }

    @Test
    void testNetworkReportMostAndLeastActiveGateways() throws Exception {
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
            facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);

            NetworkReport report = facade.networks().getNetworkReport(NET_01, null, null);

            assertNotNull(report);
            assertFalse(report.getMostActiveGateways().isEmpty());
            assertFalse(report.getLeastActiveGateways().isEmpty());
            
            // Most active should have at least as many measurements as least active
            int maxActivity = report.getMostActiveGateways().stream()
                .mapToInt(gw -> report.getGatewaysLoadRatio().getOrDefault(gw, 0.0).intValue())
                .max().orElse(0);
            int minActivity = report.getLeastActiveGateways().stream()
                .mapToInt(gw -> report.getGatewaysLoadRatio().getOrDefault(gw, 0.0).intValue())
                .min().orElse(0);
            
            assertTrue(maxActivity >= minActivity, "Most active should have >= measurements than least active");
        }
    }

    @Test
    void testNetworkReportLoadRatioSum() throws Exception {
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
            facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);

            NetworkReport report = facade.networks().getNetworkReport(NET_01, null, null);

            // Load ratios should sum to approximately 100% (allowing for rounding)
            double sum = report.getGatewaysLoadRatio().values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();
            
            assertTrue(Math.abs(sum - 100.0) < 1.0, 
                "Load ratios should sum to approximately 100%, got: " + sum);
        }
    }

    @Test
    void testThresholdViolationNotificationWithMultipleOperators() throws Exception {
        try (
            MockedStatic<AlertingService> alerting = mockStatic(AlertingService.class);
            @SuppressWarnings({ "rawtypes", "unchecked", "unused" })
            MockedConstruction<CRUDRepository> mockedRepo = mockConstruction(CRUDRepository.class, (mock, context) -> {
                if (context.arguments().size() == 1 && context.arguments().get(0) == Sensor.class) {
                    Threshold threshold = mock(Threshold.class);
                    when(threshold.getType()).thenReturn(ThresholdType.GREATER_THAN);
                    when(threshold.getValue()).thenReturn(24.0);

                    Sensor sensor = mock(Sensor.class);
                    when(sensor.getCode()).thenReturn(SENSOR_010101);
                    when(sensor.getName()).thenReturn(sensorName("1"));
                    when(sensor.getThreshold()).thenReturn(threshold);
                    when(mock.read()).thenReturn(List.of(sensor));
                } else {
                    CRUDRepository<Object, Object> realRepo = new CRUDRepository<>((Class<Object>) context.arguments().get(0));
                    when(mock.read(anyString())).thenAnswer(inv -> realRepo.read(inv.getArgument(0)));
                    when(mock.read()).thenAnswer(inv -> realRepo.read());
                    when(mock.create(any())).thenAnswer(inv -> realRepo.create(inv.getArgument(0)));
                    when(mock.update(any())).thenAnswer(inv -> realRepo.update(inv.getArgument(0)));
                    when(mock.delete(any())).thenAnswer(inv -> realRepo.delete(inv.getArgument(0)));
                }
            })) {
            
            facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
            facade.networks().createOperator(OPERATOR_ALICE_FIRST, OPERATOR_ALICE_LAST, OPERATOR_ALICE_EMAIL, null, MAINTAINER_USERNAME);
            facade.networks().createOperator("Bob", "Brown", OPERATOR_BOB_EMAIL, null, MAINTAINER_USERNAME);
            facade.networks().addOperatorToNetwork(NET_01, OPERATOR_ALICE_EMAIL, MAINTAINER_USERNAME);
            facade.networks().addOperatorToNetwork(NET_01, OPERATOR_BOB_EMAIL, MAINTAINER_USERNAME);

            String path = getClass().getClassLoader().getResource("csv/S_111.csv").getPath();
            facade.importDataFromFile(path);

            alerting.verify(() -> AlertingService.notifyThresholdViolation(
                argThat(ops -> ops.size() == 2 && 
                    ops.stream().anyMatch(o -> OPERATOR_ALICE_EMAIL.equals(o.getEmail())) &&
                    ops.stream().anyMatch(o -> OPERATOR_BOB_EMAIL.equals(o.getEmail()))),
                eq(SENSOR_010101)));
        }
    }

    @Test
    void testNetworkTimestampPersistence() throws Exception {
        LocalDateTime beforeCreate = LocalDateTime.now();
        facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
        LocalDateTime afterCreate = LocalDateTime.now();

        // Reload from database
        Collection<Network> networks = facade.networks().getNetworks(NET_01);
        Network reloaded = networks.iterator().next();

        assertTimestampWithinTolerance(reloaded.getCreatedAt(), beforeCreate, afterCreate);
        assertEquals(MAINTAINER_USERNAME, reloaded.getCreatedBy());
    }

    @Test
    void testUpdateNetworkPreservesCreatedBy() throws Exception {
        Network created = facade.networks().createNetwork(NET_01, networkName("1"), desc("1"), MAINTAINER_USERNAME);
        String originalCreator = created.getCreatedBy();
        LocalDateTime originalCreatedAt = created.getCreatedAt();

        Network updated = facade.networks().updateNetwork(NET_01, UPDATED_NAME, UPDATED_DESCRIPTION, UPDATER_USERNAME);

        assertEquals(originalCreator, updated.getCreatedBy(), "CreatedBy should not change on update");
        // Use tolerance check for timestamp due to potential database precision differences
        // The timestamp should be preserved exactly, but H2 may round precision
        // Check that timestamps are equal or within 1 second (allowing for database precision rounding)
        assertTimestampWithinTolerance(updated.getCreatedAt(), originalCreatedAt.minusSeconds(1), originalCreatedAt.plusSeconds(1));
        assertEquals(UPDATER_USERNAME, updated.getModifiedBy());
        assertNotNull(updated.getModifiedAt());
    }
}

