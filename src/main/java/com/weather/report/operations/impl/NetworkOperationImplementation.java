package com.weather.report.operations.impl;

import com.weather.report.model.entities.Network;
import com.weather.report.model.UserType;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.services.AlertingService;
import com.weather.report.model.entities.Operator;
import com.weather.report.model.entities.User;
import com.weather.report.operations.NetworkOperations;
import com.weather.report.reports.NetworkReport;
import com.weather.report.reports.NetworkReportImpl;
import com.weather.report.exceptions.ElementNotFoundException;
import com.weather.report.exceptions.IdAlreadyInUseException;
import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.exceptions.UnauthorizedException;
import com.weather.report.persistence.PersistenceManager;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.ArrayList;

public class NetworkOperationImplementation implements NetworkOperations {


    CRUDRepository<Network, String> networkRepository = new CRUDRepository<>(Network.class);
    CRUDRepository<Operator, String> operatorRepository = new CRUDRepository<>(Operator.class);
    CRUDRepository<User, String> userRepository = new CRUDRepository<>(User.class);



    @Override
    public Network createNetwork(String code, String name, String description, String username)
        throws IdAlreadyInUseException, InvalidInputDataException, UnauthorizedException {

        if (code == null || code.isEmpty() || !code.matches("NET_\\d{2}") || username == null || username.isEmpty()) {
            throw new InvalidInputDataException("Invalid input data");}

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

        if (networkRepository.read(code) != null) {
            throw new IdAlreadyInUseException("Network with the same code exists");}

        Network n = new Network(code, name, description);
        n.setCreatedBy(username);
        n.setCreatedAt(java.time.LocalDateTime.now());

        networkRepository.create(n);

        return n;
    }

    @Override
    public Network updateNetwork(String code, String name, String description, String username)
        throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
        if (code == null || code.isEmpty() || username == null || username.isEmpty()) {
            throw new InvalidInputDataException("Invalid input data");}

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

        Network n = networkRepository.read(code);
        if (n == null) {
            throw new ElementNotFoundException("Network does not exist");
        }

        String originalCreatedBy = n.getCreatedBy();
        java.time.LocalDateTime originalCreatedAt = n.getCreatedAt();

        n.setName(name);
        n.setDescription(description);

        n.setModifiedBy(username);
        n.setModifiedAt(java.time.LocalDateTime.now());
        
        n.setCreatedBy(originalCreatedBy);
        n.setCreatedAt(originalCreatedAt);
        
        networkRepository.update(n);
        return n;
    }

    @Override
    public Network deleteNetwork(String code, String username)
        throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
        if (code == null || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

        Network n = networkRepository.read(code);
        if (n == null) {
            throw new ElementNotFoundException("Network does not exist");
        }

        networkRepository.delete(code);
        AlertingService.notifyDeletion(username, code, Network.class); //notify deletion

        return n;
    }

    @Override
    public Collection<Network> getNetworks(String... codes) {
        if (codes == null || codes.length == 0) {
            return networkRepository.read();
        }
    
        Collection<Network> networks = new ArrayList<>();
        for (String code : codes) {
            Network network = networkRepository.read(code);
            if (network != null) {
                networks.add(network);
            }
        }
        return networks;
    }

    @Override
    public Operator createOperator(String firstName, String lastName, String email, String phoneNumber,
        String username)
        throws InvalidInputDataException, IdAlreadyInUseException, UnauthorizedException {

        if (firstName == null || firstName.isEmpty() || 
            lastName == null || lastName.isEmpty() || 
            email == null || email.isEmpty() || 
            username == null || username.isEmpty()) {
            throw new InvalidInputDataException("Invalid input data");}

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

        if (operatorRepository.read(email) != null) {
            throw new IdAlreadyInUseException("Operator with the same email exists");}

        Operator o = new Operator(firstName, lastName, email, phoneNumber);        

        operatorRepository.create(o);

        return o;
    }

    @Override
    public Network addOperatorToNetwork(String networkCode, String operatorEmail, String username)
        throws ElementNotFoundException, InvalidInputDataException, UnauthorizedException {
        if (networkCode == null || operatorEmail == null || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

        Network n = networkRepository.read(networkCode);
        if (n == null) {
            throw new ElementNotFoundException("Network does not exist");
        }

        Operator o = operatorRepository.read(operatorEmail);
        if (o == null) {
            throw new ElementNotFoundException("Operator does not exist");
        }

        EntityManager em = PersistenceManager.getEntityManager();
        jakarta.persistence.EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            
            Network managedNetwork = em.find(Network.class, networkCode);
            Operator managedOperator = em.find(Operator.class, operatorEmail);
            
            if (managedNetwork == null) {
                throw new ElementNotFoundException("Network does not exist");
            }
            if (managedOperator == null) {
                throw new ElementNotFoundException("Operator does not exist");
            }
            
            managedNetwork.addOperator(managedOperator);
            em.flush();
            
            Network networkWithOperators = em.createQuery(
                "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.operators WHERE n.code = :code",
                Network.class)
                .setParameter("code", networkCode)
                .getSingleResult();
            
            if (networkWithOperators.getOperators() != null) {
                networkWithOperators.getOperators().size();
                for (Operator op : networkWithOperators.getOperators()) {
                    op.getEmail();
                }
            }
            
            tx.commit();
            return networkWithOperators;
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
    public NetworkReport getNetworkReport(String networkCode, String startDate, String endDate)
        throws InvalidInputDataException, ElementNotFoundException {
            if (networkCode == null) {
                throw new InvalidInputDataException("Invalid input data");
            }

            Network n = networkRepository.read(networkCode);
            if (n == null) {
                throw new ElementNotFoundException("Network does not exist");
            }

            return new NetworkReportImpl(networkCode, startDate, endDate);
    }
}