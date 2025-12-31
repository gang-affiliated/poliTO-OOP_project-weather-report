package com.weather.report.reports;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.weather.report.WeatherReport;
import com.weather.report.model.entities.Measurement;
import com.weather.report.persistence.PersistenceManager;
import jakarta.persistence.EntityManager;

public class NetworkReportImpl implements NetworkReport {
    
    private final String networkCode;
    private final String startDate;
    private final String endDate;
    private final List<Measurement> allMeasurements; // All measurements for the network
    private final List<Measurement> filteredMeasurements; // Measurements within the requested interval
    
    public NetworkReportImpl(String networkCode, String startDate, String endDate) {
        this.networkCode = networkCode;
        this.startDate = startDate;
        this.endDate = endDate;
        this.allMeasurements = loadAllMeasurements();
        this.filteredMeasurements = filterMeasurements();
    }
    
    private List<Measurement> loadAllMeasurements() {
        EntityManager em = PersistenceManager.getEntityManager();
        try {
            return em.createQuery("SELECT m FROM Measurement m WHERE m.networkCode = :networkCode", Measurement.class)
                .setParameter("networkCode", networkCode)
                .getResultList();
        } finally {
            em.close();
        }
    }
    
    private List<Measurement> filterMeasurements() {
        if (allMeasurements.isEmpty()) {
            return Collections.emptyList();
        }
        
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(WeatherReport.DATE_FORMAT);
        LocalDateTime start = startDate != null ? LocalDateTime.parse(startDate, formatter) : null;
        LocalDateTime end = endDate != null ? LocalDateTime.parse(endDate, formatter) : null;
        
        return allMeasurements.stream()
            .filter(m -> {
                LocalDateTime ts = m.getTimestamp();
                if (start != null && ts.isBefore(start)) {
                    return false;
                }
                if (end != null && ts.isAfter(end)) {
                    return false;
                }
                return true;
            })
            .collect(Collectors.toList());
    }
    
    @Override
    public String getCode() {
        return networkCode;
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
        return filteredMeasurements.size();
    }
    
    @Override
    public Collection<String> getMostActiveGateways() {
        Map<String, Long> gatewayCounts = filteredMeasurements.stream()
            .collect(Collectors.groupingBy(Measurement::getGatewayCode, Collectors.counting()));
        
        if (gatewayCounts.isEmpty()) {
            return Collections.emptyList();
        }
        
        long maxCount = Collections.max(gatewayCounts.values());
        return gatewayCounts.entrySet().stream()
            .filter(e -> e.getValue() == maxCount)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }
    
    @Override
    public Collection<String> getLeastActiveGateways() {
        Map<String, Long> gatewayCounts = filteredMeasurements.stream()
            .collect(Collectors.groupingBy(Measurement::getGatewayCode, Collectors.counting()));
        
        if (gatewayCounts.isEmpty()) {
            return Collections.emptyList();
        }
        
        long minCount = Collections.min(gatewayCounts.values());
        return gatewayCounts.entrySet().stream()
            .filter(e -> e.getValue() == minCount)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }
    
    @Override
    public Map<String, Double> getGatewaysLoadRatio() {
        Map<String, Long> gatewayCounts = filteredMeasurements.stream()
            .collect(Collectors.groupingBy(Measurement::getGatewayCode, Collectors.counting()));
        
        long total = filteredMeasurements.size();
        if (total == 0) {
            return Collections.emptyMap();
        }
        
        Map<String, Double> ratios = new HashMap<>();
        for (Map.Entry<String, Long> entry : gatewayCounts.entrySet()) {
            double ratio = (entry.getValue().doubleValue() / total) * 100.0;
            ratios.put(entry.getKey(), ratio);
        }
        return ratios;
    }
    
    @Override
    public SortedMap<Range<LocalDateTime>, Long> getHistogram() {
        SortedMap<Range<LocalDateTime>, Long> histogram = new TreeMap<>(Comparator.comparing(Range::getStart));
        
        if (allMeasurements.isEmpty()) {
            return histogram;
        }
        
        // Determine effective start and end from ALL measurements
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(WeatherReport.DATE_FORMAT);
        LocalDateTime effectiveStart = startDate != null 
            ? LocalDateTime.parse(startDate, formatter)
            : allMeasurements.stream().map(Measurement::getTimestamp).min(LocalDateTime::compareTo).orElse(null);
        LocalDateTime effectiveEnd = endDate != null
            ? LocalDateTime.parse(endDate, formatter)
            : allMeasurements.stream().map(Measurement::getTimestamp).max(LocalDateTime::compareTo).orElse(null);
        
        if (effectiveStart == null || effectiveEnd == null) {
            return histogram;
        }
        
        // Determine bucket granularity (hourly if <= 48 hours, otherwise daily)
        long hoursBetween = ChronoUnit.HOURS.between(effectiveStart, effectiveEnd);
        boolean useHourly = hoursBetween <= 48;
        
        // Create buckets and count filtered measurements
        LocalDateTime current = effectiveStart;
        
        while (!current.isAfter(effectiveEnd)) {
            LocalDateTime bucketStart = current;
            LocalDateTime bucketEnd;
            
            if (useHourly) {
                // Hourly bucket: normally full hour, but first/last may be truncated
                if (current.equals(effectiveStart)) {
                    // First bucket: start at effectiveStart, end at next hour or effectiveEnd
                    bucketEnd = current.plusHours(1).withMinute(0).withSecond(0).withNano(0);
                    if (bucketEnd.isAfter(effectiveEnd)) {
                        bucketEnd = effectiveEnd;
                    }
                } else {
                    bucketEnd = current.plusHours(1).withMinute(0).withSecond(0).withNano(0);
                    if (bucketEnd.isAfter(effectiveEnd)) {
                        bucketEnd = effectiveEnd;
                    }
                }
                current = bucketEnd;
            } else {
                // Daily bucket: normally full day, but first/last may be truncated
                if (current.equals(effectiveStart)) {
                    // First bucket: start at effectiveStart, end at next day or effectiveEnd
                    bucketEnd = current.plusDays(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
                    if (bucketEnd.isAfter(effectiveEnd)) {
                        bucketEnd = effectiveEnd;
                    }
                } else {
                    bucketEnd = current.plusDays(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
                    if (bucketEnd.isAfter(effectiveEnd)) {
                        bucketEnd = effectiveEnd;
                    }
                }
                current = bucketEnd;
            }
            
            // Count filtered measurements in this bucket
            final LocalDateTime bucketStartFinal = bucketStart;
            final LocalDateTime bucketEndFinal = bucketEnd;
            final boolean isLastBucket = bucketEnd.equals(effectiveEnd);
            
            long count = filteredMeasurements.stream()
                .filter(m -> {
                    LocalDateTime ts = m.getTimestamp();
                    if (isLastBucket) {
                        // Last bucket: [start, end] inclusive
                        return !ts.isBefore(bucketStartFinal) && !ts.isAfter(bucketEndFinal);
                    } else {
                        // Other buckets: [start, end) left-closed, right-open
                        return !ts.isBefore(bucketStartFinal) && ts.isBefore(bucketEndFinal);
                    }
                })
                .count();
            
            Range<LocalDateTime> range = new RangeImpl(bucketStart, bucketEnd, useHourly);
            histogram.put(range, count);
            
            if (bucketEnd.equals(effectiveEnd)) {
                break;
            }
        }
        
        return histogram;
    }
    
    // Inner class implementing Range interface
    private static class RangeImpl implements Range<LocalDateTime> {
        private final LocalDateTime start;
        private final LocalDateTime end;
        
        public RangeImpl(LocalDateTime start, LocalDateTime end, boolean isHourly) {
            this.start = start;
            this.end = end;
        }
        
        @Override
        public LocalDateTime getStart() {
            return start;
        }
        
        @Override
        public LocalDateTime getEnd() {
            return end;
        }
        
        @Override
        public boolean contains(LocalDateTime value) {
            // For histogram: left-closed, right-open except last bucket
            // But we don't know if this is the last bucket here, so we'll handle it in histogram logic
            return !value.isBefore(start) && value.isBefore(end);
        }
        
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || !(o instanceof Range)) return false;
            Range<?> range = (Range<?>) o;
            return Objects.equals(start, range.getStart()) && Objects.equals(end, range.getEnd());
        }
        
        @Override
        public int hashCode() {
            return Objects.hash(start, end);
        }
    }
}

