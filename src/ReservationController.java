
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
    @FXML private Button checkButton;
    @FXML private ListView<Room> roomsListView;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private Button bookButton;
    @FXML private Label statusLabel;

    private final SessionFactory sessionFactory = HibernateUtil.getSessionFactory();

    public ReservationController() {
        // Default constructor
    }

    @FXML
    private void initialize() {
        this.checkInPicker.setValue(LocalDate.now());
        this.checkOutPicker.setValue(LocalDate.now().plusDays(1L));
    }

    @FXML
    private void handleCheckAvailability() {
        LocalDate var1 = (LocalDate)this.checkInPicker.getValue();
        LocalDate var2 = (LocalDate)this.checkOutPicker.getValue();
        if (var1 != null && var2 != null && !var2.isBefore(var1)) {
           try (Session var3 = this.sessionFactory.openSession()) {
                String var4 = "SELECT b.room.id FROM Booking b\nWHERE b.checkInDate < :checkOut AND b.checkOutDate > :checkIn\n";
                Query<Integer> var5 = var3.createQuery(var4, Integer.class);
                var5.setParameter("checkIn", var1);
                var5.setParameter("checkOut", var2);
                List<Integer> var6 = var5.list();

                String var7;
                Query<Room> var8;
                if (var6.isEmpty()) {
                    var7 = "FROM Room";
                    var8 = var3.createQuery(var7, Room.class);
                } else {
                    var7 = "FROM Room r WHERE r.id NOT IN (:bookedIds)";
                    var8 = var3.createQuery(var7, Room.class);
                    var8.setParameter("bookedIds", var6);
                }

                List<Room> var9 = var8.list();
                this.roomsListView.getItems().setAll(var9);
                if (var9.isEmpty()) {
                    this.statusLabel.setText("No available rooms for the selected dates.");
                } else {
                    this.statusLabel.setText("Found " + var9.size() + " available rooms.");
                }
            } catch (Exception var12) {
                var12.printStackTrace();
                this.showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to retrieve rooms.");
            }
        } else {
            this.statusLabel.setText("Error: Invalid dates selected.");
        }
    }

    @FXML
    private void handleBooking() {
        Room var1 = (Room)this.roomsListView.getSelectionModel().getSelectedItem();
        LocalDate var2 = (LocalDate)this.checkInPicker.getValue();
        LocalDate var3 = (LocalDate)this.checkOutPicker.getValue();
        String var4 = this.firstNameField.getText();
        String var5 = this.lastNameField.getText();
        String var6 = this.emailField.getText();
        String var7 = this.phoneField.getText();

        if (var1 == null) {
            this.showAlert(Alert.AlertType.ERROR, "Booking Error", "Please select a room.");
        } else if (!var4.isEmpty() && !var5.isEmpty() && !var6.isEmpty()) {
            Transaction var8 = null;
            try (Session var9 = this.sessionFactory.openSession()) {
                var8 = var9.beginTransaction();
                Guest var10 = this.findOrCreateGuest(var9, var4, var5, var6, var7);
                Booking var11 = new Booking();
                var11.setGuest(var10);
                var11.setRoom(var1);
                var11.setCheckInDate(var2);
                var11.setCheckOutDate(var3);
                var9.persist(var11);
                var8.commit();
                
                this.showAlert(Alert.AlertType.INFORMATION, "Booking Successful", "Room " + var1.getRoomNumber() + " booked for " + var10.getFirstName() + "!");
                this.handleCheckAvailability();
                this.clearGuestFields();
            } catch (Exception var14) {
                if (var8 != null) {
                    var8.rollback();
                }
                var14.printStackTrace();
                this.showAlert(Alert.AlertType.ERROR, "Booking Error", "Failed to save booking.");
            }
        } else {
            this.showAlert(Alert.AlertType.ERROR, "Booking Error", "Please fill in all guest details.");
        }
    }

    private Guest findOrCreateGuest(Session var1, String var2, String var3, String var4, String var5) {
        Query<Guest> var6 = var1.createQuery("FROM Guest WHERE email = :email", Guest.class);
        var6.setParameter("email", var4);
        Guest var7 = (Guest)var6.uniqueResult();
        if (var7 == null) {
            var7 = new Guest();
            var7.setEmail(var4);
            var7.setFirstName(var2);
            var7.setLastName(var3);
            var7.setPhone(var5);
            var1.persist(var7);
        } else {
            var7.setFirstName(var2);
            var7.setLastName(var3);
            var7.setPhone(var5);
            var1.merge(var7);
        }
        return var7;
    }

    // --- HELPER METHODS ---

    private void showAlert(Alert.AlertType var1, String var2, String var3) {
        Alert var4 = new Alert(var1);
        var4.setTitle(var2);
        var4.setHeaderText((String)null);
        var4.setContentText(var3);
        var4.showAndWait();
    }

    private void clearGuestFields() {
        this.firstNameField.clear();
        this.lastNameField.clear();
        this.emailField.clear();
        this.phoneField.clear();
    }
}