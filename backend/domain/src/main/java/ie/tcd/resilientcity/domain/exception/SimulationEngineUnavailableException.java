package ie.tcd.resilientcity.domain.exception;

public class SimulationEngineUnavailableException extends RuntimeException {

    public SimulationEngineUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
