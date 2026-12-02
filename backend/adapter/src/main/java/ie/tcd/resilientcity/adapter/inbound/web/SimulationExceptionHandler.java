package ie.tcd.resilientcity.adapter.inbound.web;

import ie.tcd.resilientcity.domain.exception.InvalidSeedException;
import ie.tcd.resilientcity.domain.exception.InvalidSimulationInputException;
import ie.tcd.resilientcity.domain.exception.RecordsAccessException;
import ie.tcd.resilientcity.domain.exception.SimulationEngineUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns the simulation exceptions into Problem Details (RFC 9457) responses. */
@RestControllerAdvice(assignableTypes = {SimulationController.class, RoadNetworkController.class})
public class SimulationExceptionHandler {

    private static final System.Logger LOGGER = System.getLogger(SimulationExceptionHandler.class.getName());

    @ExceptionHandler({InvalidSeedException.class, InvalidSimulationInputException.class})
    public ProblemDetail handleInvalidInput(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(SimulationEngineUnavailableException.class)
    public ProblemDetail handleEngineUnavailable(SimulationEngineUnavailableException exception) {
        LOGGER.log(System.Logger.Level.WARNING, "Simulation Engine failed: " + exception.getMessage(), exception);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY, "The simulation engine could not run the simulation. Try again later.");
    }

    @ExceptionHandler(RecordsAccessException.class)
    public ProblemDetail handleRecordsUnavailable(RecordsAccessException exception) {
        LOGGER.log(System.Logger.Level.ERROR, "Records failed: " + exception.getMessage(), exception);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "The simulation ran but could not be saved. Try again later.");
    }
}
