package validation;

import fileio.MarketDataInput;
import repository.DataRepository;

public interface DataValidator {
    //Returns a warning message, or null if the point is valid
    String validate(MarketDataInput point, DataRepository repository);
}
