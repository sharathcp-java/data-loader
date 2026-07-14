package com.load.dataloader.service;

import com.load.dataloader.model.Employee;
import com.load.dataloader.repository.EmployeeRepository;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;

import java.util.List;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class FileWatcherService {

    private final Path inputDir;
    private final Path processingDir;
    private final Path archiveDir;
    private final Path errorDir;

    private final ExcelReaderService excelReaderService;
    private final EmployeeRepository employeeRepository;

    private final ExecutorService executorService =
            Executors.newSingleThreadExecutor();

    private volatile boolean running = true;

    private WatchService watchService;


    public FileWatcherService(
            ExcelReaderService excelReaderService,
            EmployeeRepository employeeRepository,
            @Value("${app.file.input-dir}") String inputDir,
            @Value("${app.file.processing-dir}") String processingDir,
            @Value("${app.file.archive-dir}") String archiveDir,
            @Value("${app.file.error-dir}") String errorDir) {

        this.excelReaderService = excelReaderService;
        this.employeeRepository = employeeRepository;

        this.inputDir = Paths.get(inputDir);
        this.processingDir = Paths.get(processingDir);
        this.archiveDir = Paths.get(archiveDir);
        this.errorDir = Paths.get(errorDir);
    }


    @PostConstruct
    public void startWatcher() throws IOException {

        createDirectories();

        watchService =
                FileSystems
                        .getDefault()
                        .newWatchService();

        inputDir.register(
                watchService,
                StandardWatchEventKinds.ENTRY_CREATE
        );

        executorService.submit(this::watchDirectory);

        System.out.println(
                "Watching directory: "
                        + inputDir.toAbsolutePath()
        );
    }


    private void createDirectories()
            throws IOException {

        Files.createDirectories(inputDir);

        Files.createDirectories(processingDir);

        Files.createDirectories(archiveDir);

        Files.createDirectories(errorDir);
    }


    private void watchDirectory() {

        while (running) {

            try {

                WatchKey watchKey =
                        watchService.take();

                for (WatchEvent<?> event :
                        watchKey.pollEvents()) {

                    if (event.kind() ==
                            StandardWatchEventKinds.OVERFLOW) {

                        continue;
                    }

                    Path fileName =
                            (Path) event.context();

                    if (!isExcelFile(fileName)) {

                        System.out.println(
                                "Ignoring non-Excel file: "
                                        + fileName
                        );

                        continue;
                    }

                    Path inputFile =
                            inputDir.resolve(fileName);

                    processFile(inputFile);
                }


                boolean valid =
                        watchKey.reset();

                if (!valid) {

                    System.err.println(
                            "WatchKey is no longer valid."
                    );

                    break;
                }

            } catch (InterruptedException exception) {

                Thread.currentThread().interrupt();

                break;

            } catch (Exception exception) {

                if (running) {
                    exception.printStackTrace();
                }
            }
        }
    }


    private boolean isExcelFile(Path fileName) {

        return fileName
                .toString()
                .toLowerCase()
                .endsWith(".xlsx");
    }


    private void processFile(Path inputFile) {

        Path processingFile =
                processingDir.resolve(
                        inputFile.getFileName()
                );

        try {

            /*
             * Temporary approach.
             *
             * Gives the OS some time to finish copying
             * the file.
             *
             * Later we can implement proper
             * file stability checking.
             */

            Thread.sleep(1000);


            /*
             * Claim the file by moving it from
             * input -> processing.
             */

            Files.move(
                    inputFile,
                    processingFile,
                    StandardCopyOption.REPLACE_EXISTING
            );


            System.out.println(
                    "Processing file: "
                            + processingFile
            );


            /*
             * Excel
             *   ↓
             * List<Employee>
             */

            List<Employee> employees =
                    excelReaderService.readEmployees(
                            processingFile.toString()
                    );


            System.out.println(
                    "Employees parsed: "
                            + employees.size()
            );


            /*
             * List<Employee>
             *      ↓
             * PostgreSQL
             */

            employeeRepository.saveAll(employees);


            /*
             * Database insert succeeded.
             *
             * processing -> archive
             */

            Path archiveFile =
                    archiveDir.resolve(
                            processingFile.getFileName()
                    );


            Files.move(
                    processingFile,
                    archiveFile,
                    StandardCopyOption.REPLACE_EXISTING
            );


            System.out.println(
                    "SUCCESS: "
                            + archiveFile.getFileName()
            );


        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            moveToErrorDirectory(processingFile);


        } catch (Exception exception) {

            System.err.println(
                    "FAILED: "
                            + inputFile.getFileName()
            );

            exception.printStackTrace();


            /*
             * There are two possible failure points:
             *
             * 1. Failure before input -> processing move.
             *
             * 2. Failure after input -> processing move.
             */

            if (Files.exists(processingFile)) {

                moveToErrorDirectory(processingFile);

            } else if (Files.exists(inputFile)) {

                moveToErrorDirectory(inputFile);
            }
        }
    }


    private void moveToErrorDirectory(
            Path sourceFile) {

        try {

            if (!Files.exists(sourceFile)) {

                return;
            }


            Path errorFile =
                    errorDir.resolve(
                            sourceFile.getFileName()
                    );


            Files.move(
                    sourceFile,
                    errorFile,
                    StandardCopyOption.REPLACE_EXISTING
            );


            System.err.println(
                    "Moved file to error directory: "
                            + errorFile
            );


        } catch (IOException exception) {

            System.err.println(
                    "Could not move file to error directory: "
                            + sourceFile
            );

            exception.printStackTrace();
        }
    }


    @PreDestroy
    public void stopWatcher() {

        running = false;


        if (watchService != null) {

            try {

                watchService.close();

            } catch (IOException exception) {

                exception.printStackTrace();
            }
        }


        executorService.shutdownNow();


        System.out.println(
                "FileWatcherService stopped."
        );
    }
}