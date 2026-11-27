# Energex-Lite

## Description

This homework implements a system for managing energy market data. It reads commands
from a JSON input file and supports importing, patching and getting data for six data
types: DAM_PRICE, DAM_PRICE_PREDICTION, GRID_LOAD, GRID_LOAD_PREDICTION, IMBALANCE_PRICE
and IMBALANCE_VOLUME.

## Architecture and OOP Design

To keep the code organized and easier to debug, I split the classes into four main packages:

- **`main` and `fileio`**: `Main` is just the entry point that sets up the input/output paths
and starts the flow. The classes in `fileio` map the JSON fields using Jackson so I can work
with regular Java objects instead of parsing raw JSON inside the logic.


- **`command`**: `CommandProcessor` goes through the list of commands in order and delegates
the work to the repository. I kept `Clock` as a separate class to track the simulated time and
handle timestamp updates, since mixing time logic directly into the command loop made it messy.


- **`repository`**: `DataRepository` holds the data grouped by type and date. Each `DailyMarket` 
object represents a single day and is initialized using `TemplateLoader`, which loads the JSON
template with the required metadata and empty interval slots. Organizing everything around a daily
object matched how the output templates are structured.


- **`validation`**: Instead of writing long `if-else` chains for every command, I created the
`DataValidator` interface and a separate validator class for each of the six data types.
`DataValidators` picks the right implementation based on the data type, so `CommandProcessor`
just calls `validate()` without caring about the specific rules.

All internal collections and interval arrays inside `DataRepository` and `DailyMarket` are kept
private, and the rest of the application only interacts with them through their public methods
(for importing, patching, or getting data).

## Architecture Changes

My first idea was to store only the received points in maps, using the date as
a key. After reviewing the requirements and the forum, I  realized that the daily
documents also need the metadata from the templates. I changed the storage design
to create a `DailyMarket` from the corresponding template when data for a day is first saved.

I also started with validation rules inside command processing. As the rules
for the six data types grew, I moved them behind the `DataValidator` interface.
This made the validation code easier to extend without putting all the checks in
one large block.

Also, in the first place I finished the homework without implementing the `Clock` system
and still got full points, but after reading the forum, I found out that it was necessary
for the manual grading.

## Use of AI

I used AI to clarify parts of the assignment, understand the Input and Output flux,
as I have rarely worked with JSON files before, help me troubleshoot some errors I
couldn't help to find by myself and to check whether I respected every rule in the
assignment.

**Made by Rares Spinu 321CA**
