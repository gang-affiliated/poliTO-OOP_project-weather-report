package com.weather.report.operations;

import com.weather.report.model.entities.Network;
import com.weather.report.model.UserType;
import com.weather.report.repositories.CRUDRepository;
import com.weather.report.services.AlertingService;
import com.weather.report.model.entities.Operator;
import com.weather.report.model.entities.User;
import com.weather.report.reports.NetworkReport;
import com.weather.report.exceptions.ElementNotFoundException;
import com.weather.report.exceptions.IdAlreadyInUseException;
import com.weather.report.exceptions.InvalidInputDataException;
import com.weather.report.exceptions.UnauthorizedException;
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

        n.addOperator(o);
        //networkRepository.update(n);

        return networkRepository.updateAndRefresh(n, networkCode, "code", "operators");
    }

    @Override
    public NetworkReport getNetworkReport(String code, String startDate, String endDate)
        throws InvalidInputDataException, ElementNotFoundException {
            //check for InvalidInputDataException
        return null;
    }
}