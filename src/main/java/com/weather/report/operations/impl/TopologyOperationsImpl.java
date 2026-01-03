package com.weather.report.operations.impl;

import com.weather.report.exceptions.ElementNotFoundException;
import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.exceptions.UnauthorizedException;
import com.weather.report.operations.TopologyOperations;
import com.weather.report.persistence.PersistenceManager;
import com.weather.report.repositories.CRUDRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import com.weather.report.model.entities.Network;
import com.weather.report.model.entities.Sensor;
import com.weather.report.model.entities.User;
import com.weather.report.model.UserType;
import com.weather.report.model.entities.Gateway;
import java.util.Collection;
import java.util.Collections;

public class TopologyOperationsImpl implements TopologyOperations{
    
    CRUDRepository<Network, String> networkRepository = new CRUDRepository<>(Network.class);
    CRUDRepository<Gateway, String> gatewayRepository = new CRUDRepository<>(Gateway.class);
    CRUDRepository<User, String> userRepository = new CRUDRepository<>(User.class);
    //CRUDRepository<Sensor, Long> sensorRepository = new CRUDRepository<>(Sensor.class);

    @Override
    public Collection<Gateway> getNetworkGateways(String networkCode) throws InvalidInputDataException, ElementNotFoundException {
        if (networkCode == null || networkCode.isEmpty()) {
            throw new InvalidInputDataException("Network code is required");
        }

        EntityManager em = PersistenceManager.getEntityManager();
        try {
            Network network = em.createQuery(
                "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.gateways WHERE n.code = :networkCode",
                Network.class)
                .setParameter("networkCode", networkCode)
                .getResultList()
                .stream()
                .findFirst()
                .orElse(null);

        if (network == null) {
            throw new ElementNotFoundException("Network not found");
        }

        Collection<Gateway> gateways = network.getGateways();
        if (gateways == null) {
            return Collections.emptyList();
        }
        
        gateways.size();

        return gateways;
        } finally {
            em.close();
        }
    }

    @Override
    public Network connectGateway(String networkCode, String gatewayCode, String username) throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
        if (networkCode == null || networkCode.isEmpty() || gatewayCode == null || gatewayCode.isEmpty() || username == null || username.isEmpty()) {
            throw new InvalidInputDataException("Invalid input data");
        }
       
        EntityManager em = PersistenceManager.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try{
            tx.begin();
            
            Network managedNetwork = em.find(Network.class, networkCode);
            if (managedNetwork == null) {
                throw new ElementNotFoundException("Network not found");
            }
            
            Gateway managedGateway = em.find(Gateway.class, gatewayCode);
            if (managedGateway == null) {
                throw new ElementNotFoundException("Gateway not found");
            }
            
            User user = userRepository.read(username);
            if (user == null || user.getType() != UserType.MAINTAINER) {
                throw new UnauthorizedException("User not authorized");
            }

            managedNetwork.addGateway(managedGateway);
            em.flush();

            Network networkWithGateways = em.createQuery(
                "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.gateways WHERE n.code = :networkCode",
                Network.class)
                .setParameter("networkCode", networkCode)
                .getSingleResult();
            
            if (networkWithGateways.getGateways() != null) {
                networkWithGateways.getGateways().size();
            }

            tx.commit();
            return networkWithGateways;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
    
    @Override
    public Network disconnectGateway(String networkCode, String gatewayCode, String username) throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
        if (networkCode == null || networkCode.isEmpty() || gatewayCode == null || gatewayCode.isEmpty() || username == null || username.isEmpty()) {
            throw new InvalidInputDataException("Invalid input data");
        }

        EntityManager em = PersistenceManager.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try{
            tx.begin();

        Network network = em.createQuery(
            "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.gateways WHERE n.code = :networkCode",
            Network.class)
            .setParameter("networkCode", networkCode)
            .getResultList()
            .stream()
            .findFirst()
            .orElse(null);
        if (network == null) {
            throw new ElementNotFoundException("Network not found");
        }

        Gateway gateway = em.find(Gateway.class, gatewayCode);

        if (gateway == null) {
            throw new ElementNotFoundException("Gateway not found");
        }

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User not authorized");
        }
        
        if (network.getGateways() == null || 
            !network.getGateways().stream().anyMatch(gw -> gw.getCode().equals(gatewayCode))) {
            throw new ElementNotFoundException("Gateway not connected to network");
        }
        
        network.removeGateway(gateway);
        em.flush();

        Network networkWithGateways = em.createQuery(
            "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.gateways WHERE n.code = :networkCode",
            Network.class)
            .setParameter("networkCode", networkCode)
            .getResultList()
            .stream()
            .findFirst()
            .orElse(null);
            if (networkWithGateways.getGateways() != null) {
                networkWithGateways.getGateways().size();
            }

            tx.commit();
            return networkWithGateways;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
    
    @Override
    public Collection<Sensor> getGatewaySensors(String gatewayCode) throws InvalidInputDataException, ElementNotFoundException {
      if (gatewayCode == null || gatewayCode.isEmpty()) {
        throw new InvalidInputDataException("Gateway code is required");
      }

      EntityManager em = PersistenceManager.getEntityManager();
      try {
        Gateway gateway = em.createQuery(
            "SELECT g FROM Gateway g LEFT JOIN FETCH g.sensors WHERE g.code = :gatewayCode",
            Gateway.class)
          .setParameter("gatewayCode", gatewayCode)
          .getResultStream()
          .findFirst()
          .orElse(null);

        if (gateway == null) {
          throw new ElementNotFoundException("Gateway not found");
        }

        Collection<Sensor> sensors = gateway.getSensors();
        return sensors == null ? java.util.Collections.emptyList() : sensors;

      } finally {
        em.close();
      }
    }

    @Override
    public Gateway connectSensor(String sensorCode, String gatewayCode, String username) throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
      if (sensorCode == null || sensorCode.isEmpty()
          || gatewayCode == null || gatewayCode.isEmpty()
          || username == null || username.isEmpty()) {
        throw new InvalidInputDataException("Invalid input data");
      }

      EntityManager em = PersistenceManager.getEntityManager();
      EntityTransaction tx = em.getTransaction();

      try {
        tx.begin();

        Gateway managedGateway = em.find(Gateway.class, gatewayCode);
        if (managedGateway == null) {
          throw new ElementNotFoundException("Gateway not found");
        }

        Sensor managedSensor = em.find(Sensor.class, sensorCode);
        if (managedSensor == null) {
          throw new ElementNotFoundException("Sensor not found");
        }

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
          throw new UnauthorizedException("User not authorized");
        }

        managedGateway.addSensor(managedSensor);
        em.flush();

        Gateway gatewayWithSensors = em.createQuery(
            "SELECT g FROM Gateway g LEFT JOIN FETCH g.sensors WHERE g.code = :gatewayCode",
            Gateway.class)
          .setParameter("gatewayCode", gatewayCode)
          .getSingleResult();

        if (gatewayWithSensors.getSensors() != null) {
          gatewayWithSensors.getSensors().size();
        }

        tx.commit();
        return gatewayWithSensors;

      } catch (RuntimeException e) {
        if (tx.isActive()) {
          tx.rollback();
        }
        throw e;
      } finally {
        em.close();
      }
    }
    
    @Override
    public Gateway disconnectSensor(String sensorCode, String gatewayCode, String username) throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
      if (sensorCode == null || sensorCode.isEmpty()
          || gatewayCode == null || gatewayCode.isEmpty()
          || username == null || username.isEmpty()) {
        throw new InvalidInputDataException("Invalid input data");
      }

      EntityManager em = PersistenceManager.getEntityManager();
      EntityTransaction tx = em.getTransaction();

      try {
        tx.begin();

        Gateway managedGateway = em.find(Gateway.class, gatewayCode);
        if (managedGateway == null) {
          throw new ElementNotFoundException("Gateway not found");
        }

        Sensor managedSensor = em.find(Sensor.class, sensorCode);
        if (managedSensor == null) {
          throw new ElementNotFoundException("Sensor not found");
        }

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
          throw new UnauthorizedException("User not authorized");
        }

        Collection<Sensor> current = managedGateway.getSensors();
        if (current == null || !current.contains(managedSensor)) {
          throw new ElementNotFoundException("Sensor not connected to gateway");
        }

        managedGateway.removeSensor(managedSensor);
        em.flush();

        Gateway gatewayWithSensors = em.createQuery(
            "SELECT g FROM Gateway g LEFT JOIN FETCH g.sensors WHERE g.code = :gatewayCode",
            Gateway.class)
          .setParameter("gatewayCode", gatewayCode)
          .getSingleResult();

        if (gatewayWithSensors.getSensors() != null) {
          gatewayWithSensors.getSensors().size();
        }

        tx.commit();
        return gatewayWithSensors;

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
