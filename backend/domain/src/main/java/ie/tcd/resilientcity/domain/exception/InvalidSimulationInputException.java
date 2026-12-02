package ie.tcd.resilientcity.domain.exception;

public class InvalidSimulationInputException extends RuntimeException {

    public InvalidSimulationInputException(String message) {
        super(message);
    }
}
