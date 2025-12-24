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

    /**
   * Forces initialization of collection fields on an entity while the EntityManager is open.
   * This prevents LazyInitializationException when the EntityManager is closed.
   * 
   * @param entity the entity whose collections should be initialized
   * @param collectionPaths the names of collection fields to initialize
   */
    private void initializeCollections(T entity, String... collectionPaths) {
      if (entity == null || collectionPaths == null || collectionPaths.length == 0) {
        return;
      }
      
      for (String path : collectionPaths) {
        try {
          // Use getter method (more reliable than field access)
          String getterName = "get" + path.substring(0, 1).toUpperCase() + path.substring(1);
          java.lang.reflect.Method getter = entityClass.getMethod(getterName);
          Object collection = getter.invoke(entity);
          if (collection != null && collection instanceof java.util.Collection) {
            java.util.Collection<?> col = (java.util.Collection<?>) collection;
            // Force initialization by accessing size and iterating through all elements
            col.size(); // This forces Hibernate to load the collection
            // Iterate through all elements to ensure they're fully loaded
            for (Object item : col) {
              if (item != null) {
                // Access the item to force initialization
                item.hashCode(); // This ensures the item is fully loaded
              }
            }
            // Access iterator to ensure collection is fully materialized
            col.iterator().hasNext(); // Additional access to ensure initialization
          }
        } catch (NoSuchMethodException e) {
          // If getter doesn't exist, try field access as fallback
          try {
            java.lang.reflect.Field field = entityClass.getDeclaredField(path);
            field.setAccessible(true);
            Object collection = field.get(entity);
            if (collection != null && collection instanceof java.util.Collection) {
              java.util.Collection<?> col = (java.util.Collection<?>) collection;
              col.size();
              for (Object item : col) {
                if (item != null) {
                  item.hashCode();
                }
              }
              col.iterator().hasNext();
            }
            field.setAccessible(false);
          } catch (Exception fieldEx) {
            // Try parent class
            try {
              Class<?> superClass = entityClass.getSuperclass();
              if (superClass != null) {
                java.lang.reflect.Field field = superClass.getDeclaredField(path);
                field.setAccessible(true);
                Object collection = field.get(entity);
                if (collection != null && collection instanceof java.util.Collection) {
                  java.util.Collection<?> col = (java.util.Collection<?>) collection;
                  col.size();
                  for (Object item : col) {
                    if (item != null) {
                      item.hashCode();
                    }
                  }
                  col.iterator().hasNext();
                }
                field.setAccessible(false);
              }
            } catch (Exception superEx) {
              // Ignore if we can't access it
            }
          }
        } catch (Exception e) {
          // Ignore if we can't access it
        }
      }
    }

  //need to refresh after operations to get the latest data

  /**
 * Updates an existing entity and returns it with specified collections eagerly fetched.
 * This method updates the entity, then re-reads it with collections loaded to avoid
 * LazyInitializationException that has occured in the tests addOperatorToNetwork()
 * since they don't modify collections and tests don't access collections.
 *
 * 
 * @param entity entity with new state
 * @param id the identifier of the entity
 * @param idFieldName the name of the ID field (e.g., "code", "email", "id")
 * @param collectionPaths varargs of collection property names to eagerly fetch (e.g., "operators")
 * @return updated entity with collections loaded
 */
public T updateAndRefresh(T entity, ID id, String idFieldName, String... collectionPaths) {
  EntityManager em = PersistenceManager.getEntityManager();
  EntityTransaction tx = em.getTransaction();

  try {
      tx.begin();
      T managed = em.merge(entity);
      em.flush(); // Ensure changes are persisted before querying
      tx.commit();
      
      // If collections are specified, re-read with collections
      if (collectionPaths != null && collectionPaths.length > 0) {
          // Build JOIN FETCH query
          StringBuilder queryBuilder = new StringBuilder("SELECT e FROM ");
          queryBuilder.append(getEntityName()).append(" e");
          
          for (String path : collectionPaths) {
              queryBuilder.append(" LEFT JOIN FETCH e.").append(path);
          }
          
          queryBuilder.append(" WHERE e.").append(idFieldName).append(" = :id");

           //use the query builder to create the query
          List<T> results = em.createQuery(queryBuilder.toString(), entityClass)
              .setParameter("id", id)
              .getResultList();
          
          if (!results.isEmpty()) {
            T result = results.get(0);

            //force initialization of the collections while EM is still open
            // This must happen BEFORE the EntityManager closes
            initializeCollections(result, collectionPaths);

              return result;
          }
      }
      
      return managed;
  } catch (RuntimeException e) {
      if (tx.isActive()) {
          tx.rollback();
      }
      throw e;
  } finally {
      em.close();
  }
}

  }