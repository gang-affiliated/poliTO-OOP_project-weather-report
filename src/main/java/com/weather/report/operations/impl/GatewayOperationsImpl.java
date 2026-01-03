package com.weather.report.operations.impl;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.weather.report.WeatherReport;
import com.weather.report.exceptions.ElementNotFoundException;
import com.weather.report.exceptions.IdAlreadyInUseException;
import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.exceptions.UnauthorizedException;
import com.weather.report.model.UserType;
import com.weather.report.model.entities.Gateway;
import com.weather.report.model.entities.Measurement;
import com.weather.report.model.entities.Parameter;
import com.weather.report.model.entities.User;
import com.weather.report.operations.GatewayOperations;
import com.weather.report.reports.GatewayReport;
import com.weather.report.reports.Report;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.repositories.MeasurementRepository;
import com.weather.report.services.AlertingService;

public class GatewayOperationsImpl implements GatewayOperations {

  private static final String GATEWAY_CODE_REGEX = "^GW_\\d{4}$";

  private final CRUDRepository<User, String> userRepository;
  private final CRUDRepository<Gateway, String> gatewayRepository;
  private final CRUDRepository<Parameter, Long> parameterRepository;
  private final MeasurementRepository measurementRepository;

  public GatewayOperationsImpl() {
    this.userRepository = new CRUDRepository<>(User.class);
    this.gatewayRepository = new CRUDRepository<>(Gateway.class);
    this.parameterRepository = new CRUDRepository<>(Parameter.class);
    this.measurementRepository = new MeasurementRepository();
  }

  @Override
  public Gateway createGateway(String code, String name, String description, String username)
      throws IdAlreadyInUseException, InvalidInputDataException, UnauthorizedException {

    if (code == null || code.isBlank()) {
      throw new InvalidInputDataException("Gateway code is mandatory");
    }
    if (username == null || username.isEmpty()) {
      throw new InvalidInputDataException("Invalid input data");
    }

    validateMaintainer(username);
    if (!code.matches(GATEWAY_CODE_REGEX)) {
      throw new InvalidInputDataException("Gateway code must follow GW_####");
    }

    if (gatewayRepository.read(code) != null) {
      throw new IdAlreadyInUseException("Gateway code already in use");
    }

    Gateway gateway = new Gateway(code, name, description);

    gateway.setCreatedBy(username);
    gateway.setCreatedAt(LocalDateTime.now());

    return gatewayRepository.create(gateway);
  }



  @Override
  public Gateway updateGateway(String code, String name, String description, String username)
      throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    if (code == null || code.isBlank()) {
      throw new InvalidInputDataException("Gateway code is mandatory");
    }

    Gateway gateway = gatewayRepository.read(code);
    if (gateway == null) {
      throw new ElementNotFoundException("Gateway not found");
    }

    validateMaintainer(username);

    String originalCreatedBy = gateway.getCreatedBy();
    LocalDateTime originalCreatedAt = gateway.getCreatedAt();

    if (name != null) {
      gateway.setName(name);
    }
    if (description != null) {
      gateway.setDescription(description);
    }

    gateway.setModifiedBy(username);
    gateway.setModifiedAt(LocalDateTime.now());
    
    gateway.setCreatedBy(originalCreatedBy);
    gateway.setCreatedAt(originalCreatedAt);

    return gatewayRepository.update(gateway);
  }


  @Override
  public Gateway deleteGateway(String code, String username)
      throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    if (code == null || code.isBlank()) {
      throw new InvalidInputDataException("Gateway code is mandatory");
    }

    Gateway gateway = gatewayRepository.read(code);
    if (gateway == null) {
      throw new ElementNotFoundException("Gateway not found");
    }

    validateMaintainer(username);

    Gateway deleted = gatewayRepository.delete(code);

    AlertingService.notifyDeletion(username, code, Gateway.class);

    return deleted;
  }


  @Override
  public Collection<Gateway> getGateways(String... gatewayCodes) {
    List<Gateway> all = gatewayRepository.read();

    if (gatewayCodes == null || gatewayCodes.length == 0) {
      return all;
    }

    List<String> wanted = List.of(gatewayCodes);

    return all.stream()
        .filter(g -> wanted.contains(g.getCode()))
        .collect(Collectors.toList());
  }

  @Override
  public Parameter createParameter(String gatewayCode, String code, String name, String description, double value,
      String username)
      throws IdAlreadyInUseException, InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    validateMaintainer(username);

    if (gatewayCode == null || gatewayCode.isBlank()) {
      throw new InvalidInputDataException("Gateway code is mandatory");
    }
    if (code == null || code.isBlank()) {
      throw new InvalidInputDataException("Parameter code is mandatory");
    }

    Gateway gateway = gatewayRepository.read(gatewayCode);
    if (gateway == null) {
      throw new ElementNotFoundException("Gateway not found");
    }

    boolean alreadyExists = gateway.getParameters().stream()
        .anyMatch(p -> code.equals(p.getCode()));
    if (alreadyExists) {
      throw new IdAlreadyInUseException("Parameter code already exists in gateway");
    }

    Parameter parameter = new Parameter(gateway, code, name, description, value);

    gateway.getParameters().add(parameter);

    gateway.setModifiedBy(username);
    gateway.setModifiedAt(LocalDateTime.now());

    gatewayRepository.update(gateway);
    return parameterRepository.create(parameter);
  }

  @Override
  public Parameter updateParameter(String gatewayCode, String code, double value, String username)
      throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {

    if (gatewayCode == null || gatewayCode.isBlank()) {
      throw new InvalidInputDataException("Gateway code is mandatory");
    }
    if (code == null) {
      throw new InvalidInputDataException("Parameter code cannot be null");
    }

    Gateway gateway = gatewayRepository.read(gatewayCode);
    if (gateway == null) {
      throw new ElementNotFoundException("Gateway not found");
    }

    validateMaintainer(username);

    Parameter parameter = gateway.getParameters().stream()
        .filter(p -> code.equals(p.getCode()))
        .findFirst()
        .orElse(null);

    if (parameter == null) {
      throw new ElementNotFoundException("Parameter not found");
    }

    parameter.setValue(value);

    gateway.setModifiedBy(username);
    gateway.setModifiedAt(LocalDateTime.now());

    gatewayRepository.update(gateway);
    return parameterRepository.update(parameter);
  }


  @Override
  public GatewayReport getGatewayReport(String code, String startDate, String endDate)
      throws ElementNotFoundException, InvalidInputDataException {

    if (code == null || code.isBlank()) {
      throw new InvalidInputDataException("Gateway code is mandatory");
    }

    Gateway gateway = gatewayRepository.read(code);
    if (gateway == null) {
      throw new ElementNotFoundException("Gateway not found");
    }

    DateTimeFormatter formatter = DateTimeFormatter.ofPattern(WeatherReport.DATE_FORMAT);

    LocalDateTime start = null;
    LocalDateTime end = null;

    try {
      if (startDate != null) {
        start = LocalDateTime.parse(startDate, formatter);
      }
      if (endDate != null) {
        end = LocalDateTime.parse(endDate, formatter);
      }
    } catch (Exception e) {
      throw new InvalidInputDataException("Invalid date format");
    }

    if (start != null && end != null && start.isAfter(end)) {
      throw new InvalidInputDataException("startDate must be <= endDate");
    }

    final LocalDateTime finalStart = start;
    final LocalDateTime finalEnd = end;

    List<Measurement> gatewayMeasurements = measurementRepository.read().stream()
        .filter(m -> code.equals(m.getGatewayCode()))
        .collect(Collectors.toList());

    List<Measurement> filtered = gatewayMeasurements.stream()
        .filter(m -> (finalStart == null || !m.getTimestamp().isBefore(finalStart)))
        .filter(m -> (finalEnd == null || !m.getTimestamp().isAfter(finalEnd)))
        .sorted(Comparator.comparing(Measurement::getTimestamp))
        .collect(Collectors.toList());

    long total = filtered.size();

    Map<String, Long> countBySensor = filtered.stream()
        .collect(Collectors.groupingBy(Measurement::getSensorCode, Collectors.counting()));

    Collection<String> mostActive = new ArrayList<>();
    Collection<String> leastActive = new ArrayList<>();

    if (!countBySensor.isEmpty()) {
      long max = countBySensor.values().stream().max(Long::compare).orElse(0L);
      long min = countBySensor.values().stream().min(Long::compare).orElse(0L);

      mostActive = countBySensor.entrySet().stream()
          .filter(e -> e.getValue() == max)
          .map(Map.Entry::getKey)
          .collect(Collectors.toList());

      leastActive = countBySensor.entrySet().stream()
          .filter(e -> e.getValue() == min)
          .map(Map.Entry::getKey)
          .collect(Collectors.toList());
    }

    Map<String, Double> loadRatio = new HashMap<>();
    if (total > 0) {
      for (Map.Entry<String, Long> entry : countBySensor.entrySet()) {
        loadRatio.put(entry.getKey(), (entry.getValue() * 100.0) / total);
      }
    }

    double expectedMean = getGatewayParameterValue(gateway, Parameter.EXPECTED_MEAN_CODE);
    double expectedStdDev = getGatewayParameterValue(gateway, Parameter.EXPECTED_STD_DEV_CODE);

    Collection<String> outliers = new ArrayList<>();
    if (!countBySensor.isEmpty()) {
      Map<String, Double> meanBySensor = filtered.stream()
          .collect(Collectors.groupingBy(
              Measurement::getSensorCode,
              Collectors.averagingDouble(Measurement::getValue)));

      for (Map.Entry<String, Double> entry : meanBySensor.entrySet()) {
        double mean = entry.getValue();
        if (Math.abs(mean - expectedMean) >= 2.0 * expectedStdDev) {
          outliers.add(entry.getKey());
        }
      }
    }

    double battery = getGatewayParameterValue(gateway, Parameter.BATTERY_CHARGE_PERCENTAGE_CODE);

    SortedMap<Report.Range<Duration>, Long> histogram =
        buildHistogram(gatewayMeasurements, startDate, endDate, formatter);

    return new SimpleGatewayReport(
        code,
        startDate,
        endDate,
        total,
        mostActive,
        leastActive,
        loadRatio,
        outliers,
        battery,
        histogram
    );
  }

  private void validateMaintainer(String username) throws UnauthorizedException {
    if (username == null || username.isBlank()) {
      throw new UnauthorizedException("Missing username");
    }

    User user = userRepository.read(username);
    if (user == null) {
      throw new UnauthorizedException("User not found");
    }

    if (user.getType() != UserType.MAINTAINER) {
      throw new UnauthorizedException("User not authorized");
    }
  }

  private double getGatewayParameterValue(Gateway gateway, String code) {
    return gateway.getParameters().stream()
        .filter(p -> code.equals(p.getCode()))
        .map(Parameter::getValue)
        .findFirst()
        .orElse(0.0);
  }

  private SortedMap<Report.Range<Duration>, Long> buildHistogram(
      List<Measurement> gatewayMeasurements,
      String startDate,
      String endDate,
      DateTimeFormatter formatter
  ) {

    if (gatewayMeasurements == null || gatewayMeasurements.isEmpty()) {
      return new TreeMap<>(Comparator.comparing(r -> r.getStart().toNanos()));
    }

    LocalDateTime effectiveStart = null;
    LocalDateTime effectiveEnd = null;

    try {
      if (startDate != null) {
        effectiveStart = LocalDateTime.parse(startDate, formatter);
      } else {
        effectiveStart = gatewayMeasurements.stream()
            .map(Measurement::getTimestamp)
            .min(LocalDateTime::compareTo)
            .orElse(null);
      }

      if (endDate != null) {
        effectiveEnd = LocalDateTime.parse(endDate, formatter);
      } else {
        effectiveEnd = gatewayMeasurements.stream()
            .map(Measurement::getTimestamp)
            .max(LocalDateTime::compareTo)
            .orElse(null);
      }
    } catch (Exception e) {
      return new TreeMap<>(Comparator.comparing(r -> r.getStart().toNanos()));
    }

    if (effectiveStart == null || effectiveEnd == null) {
      return new TreeMap<>(Comparator.comparing(r -> r.getStart().toNanos()));
    }

    final LocalDateTime finalEffectiveStart = effectiveStart;
    final LocalDateTime finalEffectiveEnd = effectiveEnd;

    List<Measurement> inEffectiveWindow = gatewayMeasurements.stream()
        .filter(m -> !m.getTimestamp().isBefore(finalEffectiveStart))
        .filter(m -> !m.getTimestamp().isAfter(finalEffectiveEnd))
        .sorted(Comparator.comparing(Measurement::getTimestamp))
        .collect(Collectors.toList());

    if (inEffectiveWindow.size() < 2) {
      return new TreeMap<>(Comparator.comparing(r -> r.getStart().toNanos()));
    }

    List<Duration> deltas = new ArrayList<>();
    for (int i = 0; i < inEffectiveWindow.size() - 1; i++) {
      Duration d = Duration.between(inEffectiveWindow.get(i).getTimestamp(),
          inEffectiveWindow.get(i + 1).getTimestamp());
      deltas.add(d);
    }

    long minNanos = deltas.stream().mapToLong(Duration::toNanos).min().orElse(0L);
    long maxNanos = deltas.stream().mapToLong(Duration::toNanos).max().orElse(0L);
    long span = maxNanos - minNanos;

    SortedMap<Report.Range<Duration>, Long> histogram =
        new TreeMap<>(Comparator
            .comparing((Report.Range<Duration> r) -> r.getStart().toNanos())
            .thenComparing(r -> r.getEnd().toNanos())
            .thenComparing(r -> ((DurationRange) r).bucketIndex));
    List<DurationRange> buckets = new ArrayList<>();

    for (int i = 0; i < 20; i++) {
      long startNanos = minNanos + (span * i) / 20;
      long endNanos = (i == 19) ? maxNanos : (minNanos + (span * (i + 1)) / 20);
      boolean last = (i == 19);
      buckets.add(new DurationRange(Duration.ofNanos(startNanos), Duration.ofNanos(endNanos), last, i));
    }

    long[] counts = new long[20];

    if (span == 0) {
      counts[19] = deltas.size();
    } else {
      for (Duration d : deltas) {
        long nanos = d.toNanos();
        int idx = (int) (((nanos - minNanos) * 20) / span);
        if (idx >= 20) {
          idx = 19;
        }
        counts[idx]++;
      }
    }

    for (int i = 0; i < 20; i++) {
      histogram.put(buckets.get(i), counts[i]);
    }

    return histogram;
  }

  private static class SimpleGatewayReport implements GatewayReport {

    private final String code;
    private final String startDate;
    private final String endDate;
    private final long numberOfMeasurements;

    private final Collection<String> mostActiveSensors;
    private final Collection<String> leastActiveSensors;
    private final Map<String, Double> sensorsLoadRatio;
    private final Collection<String> outlierSensors;
    private final double batteryChargePercentage;
    private final SortedMap<Range<Duration>, Long> histogram;

    public SimpleGatewayReport(
        String code,
        String startDate,
        String endDate,
        long numberOfMeasurements,
        Collection<String> mostActiveSensors,
        Collection<String> leastActiveSensors,
        Map<String, Double> sensorsLoadRatio,
        Collection<String> outlierSensors,
        double batteryChargePercentage,
        SortedMap<Range<Duration>, Long> histogram
    ) {
      this.code = code;
      this.startDate = startDate;
      this.endDate = endDate;
      this.numberOfMeasurements = numberOfMeasurements;
      this.mostActiveSensors = mostActiveSensors;
      this.leastActiveSensors = leastActiveSensors;
      this.sensorsLoadRatio = sensorsLoadRatio;
      this.outlierSensors = outlierSensors;
      this.batteryChargePercentage = batteryChargePercentage;
      this.histogram = histogram;
    }

    @Override
    public String getCode() {
      return code;
    }

    @Override
    public String getStartDate() {
      return startDate;
    }

    @Override
    public String getEndDate() {
      return endDate;
    }

    @Override
    public long getNumberOfMeasurements() {
      return numberOfMeasurements;
    }

    @Override
    public Collection<String> getMostActiveSensors() {
      return mostActiveSensors;
    }

    @Override
    public Collection<String> getLeastActiveSensors() {
      return leastActiveSensors;
    }

    @Override
    public Map<String, Double> getSensorsLoadRatio() {
      return sensorsLoadRatio;
    }

    @Override
    public Collection<String> getOutlierSensors() {
      return outlierSensors;
    }

    @Override
    public double getBatteryChargePercentage() {
      return batteryChargePercentage;
    }

    @Override
    public SortedMap<Range<Duration>, Long> getHistogram() {
      return histogram;
    }
  }

  private static class DurationRange implements Report.Range<Duration> {

    private final Duration start;
    private final Duration end;
    private final boolean inclusiveEnd;
    private final int bucketIndex;

    public DurationRange(Duration start, Duration end, boolean inclusiveEnd, int bucketIndex) {
      this.start = start;
      this.end = end;
      this.inclusiveEnd = inclusiveEnd;
      this.bucketIndex = bucketIndex;
    }

    @Override
    public Duration getStart() {
      return start;
    }

    @Override
    public Duration getEnd() {
      return end;
    }

    @Override
    public boolean contains(Duration value) {
      if (value == null) {
        return false;
      }
      long v = value.toNanos();
      long s = start.toNanos();
      long e = end.toNanos();

      if (inclusiveEnd) {
        return v >= s && v <= e;
      }
      return v >= s && v < e;
    }
  }
}
