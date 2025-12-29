package com.weather.report.repositories;

import java.util.List;

import com.weather.report.persistence.PersistenceManager;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

/**
 * Generic repository exposing basic CRUD operations backed by the persistence
 * layer.
 * <p>
 * Concrete repositories extend/compose this class to centralise common database
 * access
 * logic for all entities, as described in the README.
 *
 * @param <T>  entity type
 * @param <ID> identifier (primary key) type
 */
public class CRUDRepository<T, ID> {

  protected Class<T> entityClass;

  /**
   * Builds a repository for the given entity class.
   *
   * @param entityClass entity class handled by this repository
   */
  public CRUDRepository(Class<T> entityClass) {
    this.entityClass = entityClass;
  }

  /**
   * Given an entity class retrieves the name of the entity to be used in the
   * queries.
   * 
   * @return the name of the entity (to be used in queries)
   */
  protected String getEntityName() {
    Entity ea = entityClass.getAnnotation(jakarta.persistence.Entity.class);
    if (ea == null)
      throw new IllegalArgumentException("Class " + this.entityClass.getName() + " must be annotated as @Entity");
    if (ea.name().isEmpty())
      return this.entityClass.getSimpleName();
    return ea.name();
  }

  /**
   * Persists a new entity instance.
   *
   * @param entity entity to persist
   * @return persisted entity
   * 
   * -opens entity manager (persistence manager)
   * -opens transaction
   * -begins transaction
   * -persists entity
   * -commits transaction
   * -rollbacks transaction on error
   * -closes entity manager
   */
  public T create(T entity) {
    EntityManager em = PersistenceManager.getEntityManager();
    EntityTransaction tx = em.getTransaction();

    try {
      tx.begin();
      em.persist(entity); //idk if this is semantically correct
      tx.commit();
      return entity;
    } catch (RuntimeException e) { //when rollback is needed
      if (tx.isActive()) {
        tx.rollback();
      }
      throw e;
    } finally {
      em.close();
    }
  }

  /**
   * Reads a single entity by identifier.
   *
   * @param id entity identifier (primary key)
   * @return found entity or {@code null} if absent
   * 
   * -opens entity manager (persistence manager)
   * -finds entity by id
   * -closes entity manager
   */
  public T read(ID id) {
    EntityManager em = PersistenceManager.getEntityManager();
    try {
      return em.find(entityClass, id);
    } finally {
      em.close();
    }
  }

  /**
   * Reads all entities of the managed type.
   *
   * @return list of all entities
   * 
   * -opens entity manager (persistence manager)
   * -creates query to select all entities
   * -executes query
   * -closes entity manager
   */
  public List<T> read() {
    EntityManager em = PersistenceManager.getEntityManager();
    try {
      return em.createQuery("SELECT e FROM " + getEntityName() + " e", entityClass).getResultList(); //this is JPQL
    } finally {
      em.close();
    }
  }
  /**
   * Updates an existing entity.
   *
   * @param entity entity with new state
   * @return updated entity
   * 
   * -opens entity manager (persistence manager)
   * -opens transaction
   * -begins transaction
   * -merges entity
   * -commits transaction
   * -rollbacks transaction on error
   * -closes entity manager
   */
  public T update(T entity) {
    EntityManager em = PersistenceManager.getEntityManager();
    EntityTransaction tx = em.getTransaction();

    try {
      tx.begin();
      T managed = em.merge(entity); //semantically, the returned entity is the managed one
      tx.commit();
      return managed;
    } catch (RuntimeException e) { //when rollback is needed
      if (tx.isActive()) {
        tx.rollback();
      }
      throw e;
    } finally {
      em.close();
    }
  }

  /**
   * Deletes an entity by identifier (primary key).
   *
   * @param id entity identifier (primary key)
   * @return deleted entity
   * 
   * -opens entity manager (persistence manager)
   * -opens transaction
   * -begins transaction
   * -finds entity by id
   * -removes entity
   * -commits transaction
   * -rollbacks transaction on error
   * -closes entity manager
   * 
   */
  public T delete(ID id) {
    EntityManager em = PersistenceManager.getEntityManager();
    EntityTransaction tx = em.getTransaction();

    try {
      tx.begin();
      T entity = em.find(entityClass, id);
      if (entity != null) {
        em.remove(entity);
      }
      tx.commit();
      return entity;
    } catch (RuntimeException e) { //when rollback is needed
      if (tx.isActive()) {
        tx.rollback();
      }
      throw e;
    } finally {
      em.close();
    }
  }
  
}