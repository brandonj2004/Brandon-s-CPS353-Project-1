## Computation

The system will calculate the Collatz sequence for the input number. If the current number is even, the system will divide it by 2. If the number is odd, the system will multiply it by 3 and add 1. The system will continue this process until the number reaches 1.

For example, if the input is `6`, the computation will be:

**Sample Input:**
`6`

**Sample Output:**
`6, 3, 10, 5, 16, 8, 4, 2, 1`

This computation can be CPU intensive for larger input values because the system may need to perform many repeated calculations before reaching 1.



## Multithreaded Coordinator

The `MultithreadedUser` coordinator uses a fixed thread pool to process
computation inputs concurrently.

- `MAX_THREADS` is set to **4**, limiting the thread pool to four worker threads.
- Each input value is submitted as an individual `ComputeEngine` task.
- Each task returns a `Future<ComputationResult>`.
- Results are collected in the same order as the original input values so
  the final output preserves the input order.

This allows multiple Collatz computations to run concurrently while
maintaining an organized output sequence.

## System Architecture
```mermaid
flowchart TD
    U["User / Initialization & I/O"]
    D["Data Storage"]
    C["Computation Engine"]
    O["Output / Destination"]

    subgraph N["Network API"]
        N1["User Job Request"]
        N2["Job Source / Job Destination"]
    end

    subgraph P["Process API"]
        P1["Data Stream Wrapper"]
        P2["Job and Input Management"]
    end

    subgraph CP["Conceptual API"]
        C1["Collatz Calculation"]
        C2["Even: n / 2"]
        C3["Odd: 3n + 1"]
        C4["Stop when n = 1"]
    end

    U -->|"Request: Submit Job"| D
    D -->|"Response: Job Data"| U

    U -->|"Request: Compute Sequence"| C
    C -->|"Response: Computed Sequence"| U

    D -->|"Request: Input Values"| C
    C -->|"Response: Calculation Result"| D

    U -->|"Request: Write Output"| O
    O -->|"Response: Output Status"| U

    %% Corrected API connection syntax
    U --> N1
    N1 --> N2
    D --> P1
    P1 --> P2
    C --> C1
    C1 --> C2
    C1 --> C3
    C1 --> C4
```

## Running the Networked Application

The application runs as three separate processes:

1. The datastore server listens on port `50052`.
2. The compute server listens on port `50051` and communicates with the datastore.
3. The Java client connects to the compute server and submits requests.

Start each process in a separate terminal from the project directory.

- **Terminal 1:** `./gradlew --console=plain runDatastoreServer`
- **Terminal 2:** `./gradlew --console=plain runComputeServer`
- **Terminal 3:** `./gradlew --console=plain runClient`

The client supports two input options:

- **Manual input:** Enter integers separated by commas or spaces.
- **File input:** Provide the path to a text file containing integers separated by commas or whitespace.

After selecting the input, provide an output file path. You may enter an optional delimiter to separate the computation results. Press Enter to use the default comma delimiter.

The client reads input files locally, sends integer values to the compute server through gRPC, receives the computation results, and writes them to the selected local output file.

The client displays the server response status and reports whether the computation succeeded or failed.
