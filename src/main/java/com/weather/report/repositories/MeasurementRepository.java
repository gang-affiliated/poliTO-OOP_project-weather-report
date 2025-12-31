package com.weather.report.repositories;

import com.weather.report.model.entities.Measurement;

import java.time.LocalDateTime;
import java.util.List;
import com.weather.report.persistence.PersistenceManager;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;



public class MeasurementRepository extends CRUDRepository<Measurement, Long> {

  public MeasurementRepository() {
    super(Measurement.class);
  }

  public List<Measurement> readBySensorCodeAndInterval(String sensorCode, LocalDateTime start, LocalDateTime end) {
    EntityManager em = PersistenceManager.getEntityManager();
    try {
      StringBuilder jpql = new StringBuilder("SELECT m FROM Measurement m WHERE m.sensorCode = :sensorCode");

      if (start != null) {
        jpql.append(" AND m.timestamp >= :start");
      }
      if (end != null) {
        jpql.append(" AND m.timestamp <= :end");
      }

      jpql.append(" ORDER BY m.timestamp ASC");

      TypedQuery<Measurement> query = em.createQuery(jpql.toString(), Measurement.class);
      query.setParameter("sensorCode", sensorCode);

      if (start != null) {
        query.setParameter("start", start);
      }
      if (end != null) {
        query.setParameter("end", end);
      }

      return query.getResultList();
    } finally {
      em.close();
    }
  }

}