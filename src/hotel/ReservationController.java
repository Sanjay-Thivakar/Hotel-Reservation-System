package hotel;

// All required imports
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.query.Query;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import java.time.LocalDate;
import java.util.List;

public class ReservationController {

    // FXML components
    @FXML private DatePicker checkInPicker;
    @FXML private DatePicker checkOutPicker;
    @FXML private Button checkButton; // Not strictly needed, but good to have
    @FXML private ListView<Room> roomsListView; // This is line 20
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private Button bookButton; // Not strictly needed
    @FXML private Label statusLabel;

    private final SessionFactory sessionFactory = HibernateUtil.getSessionFactory();

    @FXML
    private void initialize() {
        checkInPicker.setValue(LocalDate.now());
        checkOutPicker.setValue(LocalDate.now().plusDays(1));
    }

    @FXML
    private void handleCheckAvailability() {
        LocalDate checkIn = checkInPicker.getValue();
        LocalDate checkOut = checkOutPicker.getValue();

        if (checkIn == null || checkOut == null || checkOut.isBefore(checkIn)) {
            statusLabel.setText("Error: Invalid dates selected."); // Line 46
            return;
        }

        try (Session session = sessionFactory.openSession()) {
            String hqlBookedRooms = """
                SELECT b.room.id FROM Booking b
                WHERE b.checkInDate < :checkOut AND b.checkOutDate > :checkIn
                """;
            
            Query<Integer> bookedRoomsQuery = session.createQuery(hqlBookedRooms, Integer.class);
            bookedRoomsQuery.setParameter("checkIn", checkIn);
            bookedRoomsQuery.setParameter("checkOut", checkOut);
            List<Integer> bookedRoomIds = bookedRoomsQuery.list();

            String hqlAvailableRooms;
            Query<Room> availableRoomsQuery;

            if (bookedRoomIds.isEmpty()) {
                hqlAvailableRooms = "FROM Room";
                availableRoomsQuery = session.createQuery(hqlAvailableRooms, Room.class);
            } else {
                hqlAvailableRooms = "FROM Room r WHERE r.id NOT IN (:bookedIds)";
                availableRoomsQuery = session.createQuery(hqlAvailableRooms, Room.class);
                availableRoomsQuery.setParameter("bookedIds", bookedRoomIds);
            }

            List<Room> availableRooms = availableRoomsQuery.list();
            roomsListView.getItems().setAll(availableRooms);
            
            if (availableRooms.isEmpty()) {
                statusLabel.setText("No available rooms for the selected dates."); // Line 84
            } else {
                statusLabel.setText("Found " + availableRooms.size() + " available rooms."); // Line 86
            }

        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to retrieve rooms."); // Line 91
        }
    }

    @FXML
    private void handleBooking() {
        Room selectedRoom = roomsListView.getSelectionModel().getSelectedItem();
        LocalDate checkIn = checkInPicker.getValue();
        LocalDate checkOut = checkOutPicker.getValue();
        String firstName = firstNameField.getText();
        String lastName = lastNameField.getText();
        String email = emailField.getText();
        String phone = phoneField.getText();

        if (selectedRoom == null) {
            showAlert(Alert.AlertType.ERROR, "Booking Error", "Please select a room."); // Line 111
            return;
        }
        if (firstName.isEmpty() || lastName.isEmpty() || email.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Booking Error", "Please fill in all guest details."); // Line 115
            return;
        }

        Transaction transaction = null;
        try (Session session = sessionFactory.openSession()) {
            transaction = session.beginTransaction();
            Guest guest = findOrCreateGuest(session, firstName, lastName, email, phone);

            Booking booking = new Booking();
            booking.setGuest(guest);
            booking.setRoom(selectedRoom);
            booking.setCheckInDate(checkIn);
            booking.setCheckOutDate(checkOut);

            session.persist(booking);
            transaction.commit();

            showAlert(Alert.AlertType.INFORMATION, "Booking Successful",
                "Room " + selectedRoom.getRoomNumber() + " booked for " + guest.getFirstName() + "!"); // Line 136
            
            handleCheckAvailability();
            clearGuestFields(); // Line 141

        } catch (Exception e) {
            if (transaction != null) {
                transaction.rollback();
            }
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Booking Error", "Failed to save booking."); // Line 148
        }
    }

    private Guest findOrCreateGuest(Session session, String first, String last, String email, String phone) {
        Query<Guest> query = session.createQuery("FROM Guest WHERE email = :email", Guest.class);
        query.setParameter("email", email);
        Guest guest = query.uniqueResult();

        if (guest == null) {
            guest = new Guest();
            guest.setEmail(email);
            guest.setFirstName(first);
            guest.setLastName(last);
            guest.setPhone(phone);
            session.persist(guest);
        } else {
            guest.setFirstName(first);
            guest.setLastName(last);
            guest.setPhone(phone);
            session.merge(guest);
        }
        return guest;
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    private void clearGuestFields() {
        firstNameField.clear();
        lastNameField.clear();
        emailField.clear();
        phoneField.clear();
    }
}