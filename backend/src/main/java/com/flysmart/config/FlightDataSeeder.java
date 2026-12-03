package com.flysmart.config;

import com.flysmart.entity.Flight;
import com.flysmart.repository.FlightRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Seeds an initial realistic flight schedule dataset when the flights table is empty.
 */
@Component
public class FlightDataSeeder implements ApplicationRunner {

    private final FlightRepository flightRepository;
    private final boolean seedEnabled;

    public FlightDataSeeder(
            FlightRepository flightRepository,
            @Value("${flysmart.seed.enabled:true}") boolean seedEnabled
    ) {
        this.flightRepository = flightRepository;
        this.seedEnabled = seedEnabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedEnabled || flightRepository.count() > 0) {
            return;
        }

        LocalDate baseDate = LocalDate.now().plusDays(1);
        List<Flight> initialDataset = List.of(
                createFlight("FS101", "FlySmart Airways", "DEL", "New Delhi", "BOM", "Mumbai",
                        baseDate, 6, 30, 130, 180, "4290.00"),
                createFlight("FS102", "FlySmart Airways", "DEL", "New Delhi", "BOM", "Mumbai",
                        baseDate, 13, 15, 135, 160, "5150.00"),
                createFlight("FS103", "FlySmart Airways", "DEL", "New Delhi", "BOM", "Mumbai",
                        baseDate, 19, 45, 130, 180, "5890.00"),
                createFlight("FS201", "FlySmart Airways", "BOM", "Mumbai", "DEL", "New Delhi",
                        baseDate, 8, 10, 135, 180, "4450.00"),
                createFlight("FS202", "FlySmart Airways", "BLR", "Bengaluru", "DEL", "New Delhi",
                        baseDate, 7, 0, 165, 180, "5490.00"),
                createFlight("FS203", "FlySmart Airways", "BLR", "Bengaluru", "DEL", "New Delhi",
                        baseDate, 17, 30, 170, 150, "6250.00"),
                createFlight("FS301", "FlySmart Airways", "BOM", "Mumbai", "BLR", "Bengaluru",
                        baseDate, 10, 20, 105, 150, "3650.00"),
                createFlight("FS302", "FlySmart Airways", "BLR", "Bengaluru", "BOM", "Mumbai",
                        baseDate, 21, 15, 100, 150, "3390.00"),
                createFlight("FS401", "FlySmart Airways", "MAA", "Chennai", "HYD", "Hyderabad",
                        baseDate, 9, 0, 75, 120, "2850.00"),
                createFlight("FS402", "FlySmart Airways", "HYD", "Hyderabad", "MAA", "Chennai",
                        baseDate, 15, 40, 80, 120, "2990.00"),
                createFlight("FS501", "FlySmart Airways", "DEL", "New Delhi", "CCU", "Kolkata",
                        baseDate.plusDays(1), 11, 25, 140, 180, "4790.00"),
                createFlight("FS502", "FlySmart Airways", "CCU", "Kolkata", "BLR", "Bengaluru",
                        baseDate.plusDays(1), 16, 10, 155, 160, "5320.00"),
                createFlight("FS601", "FlySmart Airways", "BOM", "Mumbai", "GOI", "Goa",
                        baseDate.plusDays(1), 12, 5, 70, 120, "3150.00"),
                createFlight("FS602", "FlySmart Airways", "DEL", "New Delhi", "GOI", "Goa",
                        baseDate.plusDays(2), 14, 30, 155, 180, "6490.00"),
                createFlight("FS701", "FlySmart Airways", "PNQ", "Pune", "BLR", "Bengaluru",
                        baseDate.plusDays(2), 20, 0, 95, 120, "3780.00")
        );

        flightRepository.saveAll(initialDataset);
    }

    private Flight createFlight(
            String flightNumber,
            String airlineName,
            String sourceCode,
            String sourceCity,
            String destinationCode,
            String destinationCity,
            LocalDate date,
            int depHour,
            int depMinute,
            int durationMinutes,
            int totalSeats,
            String price
    ) {
        var departure = date.atTime(depHour, depMinute);
        var arrival = departure.plusMinutes(durationMinutes);
        return new Flight(
                flightNumber,
                airlineName,
                sourceCode,
                sourceCity,
                destinationCode,
                destinationCity,
                departure,
                arrival,
                totalSeats,
                new BigDecimal(price)
        );
    }
}
