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
    //we also need user repository to check for authorization
    CRUDRepository<User, String> userRepository = new CRUDRepository<>(User.class);



    @Override
    public Network createNetwork(String code, String name, String description, String username)
        throws IdAlreadyInUseException, InvalidInputDataException, UnauthorizedException {

            //check for InvalidInputDataException
        if (code == null || !code.matches("NET_\\d{2}") || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

            //check for UnauthorizedException
        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

            //check for IdAlreadyInUseException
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
            //check for InvalidInputDataException
        if (code == null || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

            //check for UnauthorizedException
        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

            //check for ElementNotFoundException
        Network n = networkRepository.read(code);
        if (n == null) {
            throw new ElementNotFoundException("Network does not exist");
        }

        //allowed to be null
        n.setName(name);
        n.setDescription(description);

        //update audit fields
        n.setModifiedBy(username);
        n.setModifiedAt(java.time.LocalDateTime.now());
        networkRepository.update(n);
        return n;
    }

    @Override
    public Network deleteNetwork(String code, String username)
        throws InvalidInputDataException, ElementNotFoundException, UnauthorizedException {
            //check for InvalidInputDataException
        if (code == null || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

            //check for UnauthorizedException
        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

            //check for ElementNotFoundException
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

            //check for InvalidInputDataException
        if (firstName == null || lastName == null || email == null || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

            //check for UnauthorizedException
        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

            //check for IdAlreadyInUseException
        if (operatorRepository.read(email) != null) {
            throw new IdAlreadyInUseException("Operator with the same email exists");}

        Operator o = new Operator(firstName, lastName, email, phoneNumber);        

        operatorRepository.create(o);

        return o;
    }

    @Override
    public Network addOperatorToNetwork(String networkCode, String operatorEmail, String username)
        throws ElementNotFoundException, InvalidInputDataException, UnauthorizedException {
        //check for InvalidInputDataException
        if (networkCode == null || operatorEmail == null || username == null) {
            throw new InvalidInputDataException("Invalid input data");}

            //check for UnauthorizedException
        User user = userRepository.read(username);
        if (user == null || user.getType() != UserType.MAINTAINER) {
            throw new UnauthorizedException("User is missing or not authorized");}

            //check for ElementNotFoundException
        Network n = networkRepository.read(networkCode);
        if (n == null) {
            throw new ElementNotFoundException("Network does not exist");
        }

        Operator o = operatorRepository.read(operatorEmail);
        if (o == null) {
            throw new ElementNotFoundException("Operator does not exist");
        }

        // Use a single EntityManager session to update and re-read with operators loaded
        EntityManager em = PersistenceManager.getEntityManager();
        jakarta.persistence.EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            
            // Re-read both entities in the same session to ensure they're managed
            Network managedNetwork = em.find(Network.class, networkCode);
            Operator managedOperator = em.find(Operator.class, operatorEmail);
            
            if (managedNetwork == null) {
                throw new ElementNotFoundException("Network does not exist");
            }
            if (managedOperator == null) {
                throw new ElementNotFoundException("Operator does not exist");
            }
            
            // Add operator to the managed network
            managedNetwork.addOperator(managedOperator);
            em.flush(); // Ensure changes are persisted
            
            // Re-read with operators eagerly loaded using JOIN FETCH
            Network networkWithOperators = em.createQuery(
                "SELECT n FROM WR_NETWORK n LEFT JOIN FETCH n.operators WHERE n.code = :code",
                Network.class)
                .setParameter("code", networkCode)
                .getSingleResult();
            
            // Force initialization of operators collection while EM is still open
            // This ensures the collection is fully materialized before EM closes
            if (networkWithOperators.getOperators() != null) {
                // Access size to force initialization
                networkWithOperators.getOperators().size();
                // Iterate through collection to force full materialization of all elements
                for (Operator op : networkWithOperators.getOperators()) {
                    op.getEmail(); // Access each operator to ensure fully loaded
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
            //check for InvalidInputDataException
            if (networkCode == null) {
                throw new InvalidInputDataException("Invalid input data");
            }

            //check for ElementNotFoundException
            Network n = networkRepository.read(networkCode);
            if (n == null) {
                throw new ElementNotFoundException("Network does not exist");
            }

            // Create and return NetworkReport implementation
            return new NetworkReportImpl(networkCode, startDate, endDate);
    }
}