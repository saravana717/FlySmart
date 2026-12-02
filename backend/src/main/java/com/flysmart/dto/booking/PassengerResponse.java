package com.flysmart.dto.booking;

import com.flysmart.entity.Gender;
import com.flysmart.entity.Passenger;

/**
 * Passenger details included in a booking response.
 */
public record PassengerResponse(
        Long id,
        String fullName,
        int age,
        Gender gender,
        String seatNumber
) {
    public static PassengerResponse from(Passenger passenger) {
        return new PassengerResponse(
                passenger.getId(),
                passenger.getFullName(),
                passenger.getAge(),
                passenger.getGender(),
                passenger.getSeatNumber()
        );
    }
}
