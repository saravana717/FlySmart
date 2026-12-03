package com.flysmart.service.impl;

import com.flysmart.entity.Booking;
import com.flysmart.entity.Flight;
import com.flysmart.entity.Passenger;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates downloadable PDF boarding pass / e-ticket documents for confirmed bookings.
 */
@Service
public class BoardingPassPdfService {

    private static final Color NAVY = new Color(11, 31, 58);
    private static final Color SKY = new Color(2, 132, 199);
    private static final Color LIGHT_BG = new Color(241, 245, 249);
    private static final Color BORDER = new Color(203, 213, 225);
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    public byte[] generate(Booking booking) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(document, out);
            document.open();

            addHeaderBanner(document, booking);
            addFlightSection(document, booking);
            addPassengerTable(document, booking.getPassengers());
            addFareSummary(document, booking);
            addFooterNote(document);

            document.close();
            return out.toByteArray();
        } catch (DocumentException | java.io.IOException ex) {
            throw new IllegalStateException("Failed to generate boarding pass PDF.", ex);
        }
    }

    private void addHeaderBanner(Document document, Booking booking) throws DocumentException {
        PdfPTable banner = new PdfPTable(2);
        banner.setWidthPercentage(100);
        banner.setWidths(new float[]{60f, 40f});
        banner.setSpacingAfter(16f);

        Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Color.WHITE);
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(186, 230, 253));

        PdfPCell left = new PdfPCell();
        left.setBackgroundColor(NAVY);
        left.setBorder(PdfPCell.NO_BORDER);
        left.setPadding(14f);
        left.addElement(new Paragraph("FlySmart Airways", brandFont));
        left.addElement(new Paragraph("Electronic Boarding Pass & Itinerary", subFont));

        Font pnrLabelFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(203, 213, 225));
        Font pnrValueFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.WHITE);

        PdfPCell right = new PdfPCell();
        right.setBackgroundColor(NAVY);
        right.setBorder(PdfPCell.NO_BORDER);
        right.setPadding(14f);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph pnrLabel = new Paragraph("PNR REFERENCE", pnrLabelFont);
        pnrLabel.setAlignment(Element.ALIGN_RIGHT);
        Paragraph pnrValue = new Paragraph(booking.getPnr() + " (" + booking.getStatus() + ")", pnrValueFont);
        pnrValue.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(pnrLabel);
        right.addElement(pnrValue);

        banner.addCell(left);
        banner.addCell(right);
        document.add(banner);
    }

    private void addFlightSection(Document document, Booking booking) throws DocumentException {
        Flight flight = booking.getFlight();
        long durationMinutes = Duration.between(flight.getDepartureTime(), flight.getArrivalTime()).toMinutes();

        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, NAVY);
        Paragraph heading = new Paragraph("Flight Details", sectionFont);
        heading.setSpacingAfter(6f);
        document.add(heading);

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingAfter(16f);

        addKeyValueCell(table, "Airline & Flight", flight.getAirlineName() + " · " + flight.getFlightNumber());
        addKeyValueCell(
                table,
                "Route",
                flight.getSourceCode() + " (" + flight.getSourceCity() + ") -> "
                        + flight.getDestinationCode() + " (" + flight.getDestinationCity() + ")"
        );
        addKeyValueCell(table, "Departure", flight.getDepartureTime().format(DATE_TIME_FORMATTER));
        addKeyValueCell(table, "Arrival", flight.getArrivalTime().format(DATE_TIME_FORMATTER));
        addKeyValueCell(table, "Duration", (durationMinutes / 60) + "h " + (durationMinutes % 60) + "m");
        addKeyValueCell(table, "Booked At", booking.getBookedAt().format(DATE_TIME_FORMATTER));

        document.add(table);
    }

    private void addPassengerTable(Document document, List<Passenger> passengers) throws DocumentException {
        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, NAVY);
        Paragraph heading = new Paragraph("Passenger Manifest", sectionFont);
        heading.setSpacingAfter(6f);
        document.add(heading);

        PdfPTable table = new PdfPTable(5);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{8f, 42f, 12f, 18f, 20f});
        table.setSpacingAfter(16f);

        Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        String[] headers = {"#", "Passenger Name", "Age", "Gender", "Seat"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
            cell.setBackgroundColor(SKY);
            cell.setBorderColor(BORDER);
            cell.setPadding(8f);
            table.addCell(cell);
        }

        Font rowFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
        Font seatFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, NAVY);
        for (int i = 0; i < passengers.size(); i++) {
            Passenger p = passengers.get(i);
            addBodyCell(table, String.valueOf(i + 1), rowFont);
            addBodyCell(table, p.getFullName(), rowFont);
            addBodyCell(table, String.valueOf(p.getAge()), rowFont);
            addBodyCell(table, p.getGender().name(), rowFont);
            addBodyCell(table, p.getSeatNumber() != null ? p.getSeatNumber() : "TBD", seatFont);
        }

        document.add(table);
    }

    private void addFareSummary(Document document, Booking booking) throws DocumentException {
        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);
        table.setSpacingAfter(18f);

        addKeyValueCell(table, "Fare per Seat", "INR " + booking.getPricePerSeat());
        addKeyValueCell(table, "Passengers", String.valueOf(booking.getPassengerCount()));
        addKeyValueCell(table, "Total Paid", "INR " + booking.getTotalAmount());

        document.add(table);
    }

    private void addFooterNote(Document document) throws DocumentException {
        Font noteFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, Color.GRAY);
        Paragraph note = new Paragraph(
                "Please arrive at the airport at least 2 hours prior to departure with valid government ID. "
                        + "Generated by FlySmart Airline Reservation System.",
                noteFont
        );
        document.add(note);
    }

    private void addKeyValueCell(PdfPTable table, String label, String value) {
        Font labelFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.GRAY);
        Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 10, NAVY);

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(LIGHT_BG);
        cell.setBorderColor(BORDER);
        cell.setPadding(8f);
        cell.addElement(new Paragraph(label, labelFont));
        cell.addElement(new Paragraph(value, valueFont));
        table.addCell(cell);
    }

    private void addBodyCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorderColor(BORDER);
        cell.setPadding(7f);
        table.addCell(cell);
    }
}
