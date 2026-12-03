package com.flysmart.dto.booking;

import com.flysmart.entity.Gender;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Traveler details provided when creating a booking, with optional preferred cabin seat.
 */
public record PassengerRequest(
        @NotBlank(message = "Passenger full name is required.")
        @Size(min = 2, max = 100, message = "Passenger name must be between 2 and 100 characters.")
        String fullName,

        @Min(value = 0, message = "Passenger age cannot be negative.")
        @Max(value = 120, message = "Passenger age must not exceed 120.")
        int age,

        @NotNull(message = "Passenger gender is required.")
        Gender gender,

        @Pattern(
                regexp = "^$|^[1-9][0-9]{0,2}[A-Fa-f]$",
                message = "Seat number must follow cabin format (e.g. 1A, 12F)."
        )
        String seatNumber
) {
    public PassengerRequest(String fullName, int age, Gender gender) {
        this(fullName, age, gender, null);
    }
}
