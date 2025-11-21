

/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package main;

import config.config;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Scanner;


/**
 *
 * @author Asher Zane Rosada
 */
public class main {
   
     // --- Helper Methods ---

    public static void viewEmployees(config conf) {
        String query = "SELECT e_id, e_name, e_department, e_position FROM tbl_employee";
        String[] headers = {"E_ID", "Name", "Department", "Position"};
        String[] columns = {"e_id", "e_name", "e_department", "e_position"};
        conf.viewRecords(query, headers, columns);
    }

    /**
     * Retrieves the latest leave request ID after insertion.
     */
    private static int getLatestLeaveId(config con) {
        String qry = "SELECT MAX(l_id) AS last_id FROM tbl_leave_request";
        List<Map<String, Object>> result = con.fetchRecords(qry);
        if (!result.isEmpty() && result.get(0).get("last_id") instanceof Number) {
            return ((Number) result.get(0).get("last_id")).intValue();
        }
        return -1;
    }

    // --- Leave Management Functions ---

    public static void viewLeaveRequests(config conf) {
        String query = "SELECT L.l_id, E.e_name, L.l_type, L.l_start_date, L.l_end_date, " +
                       "L.l_reason, L.l_status, L.l_applied_date, L.l_approved_date, U.u_name AS Applied_By " +
                       "FROM tbl_leave_request L " +
                       "JOIN tbl_employee E ON L.e_id = E.e_id " +
                       "JOIN tbl_user U ON L.u_id = U.u_id " +
                       "ORDER BY L.l_applied_date DESC";

        String[] headers = {"L_ID", "Employee", "Type", "Start", "End", "Reason", "Status", "Applied On", "Approved On", "Applied By"};
        String[] columns = {"l_id", "e_name", "l_type", "l_start_date", "l_end_date", "l_reason", "l_status", "l_applied_date", "l_approved_date", "Applied_By"};
        conf.viewRecords(query, headers, columns);
    }

    public static void addLeaveRequest(config con, Scanner sc, int userId) {
        System.out.println("\n--- APPLY FOR LEAVE ---");

        viewEmployees(con);

        int eId = -1;
        while (eId < 0) {
            System.out.print("Enter Employee ID (e_id): ");
            if (sc.hasNextInt()) {
                eId = sc.nextInt();
                sc.nextLine();

                String checkQry = "SELECT * FROM tbl_employee WHERE e_id = ?";
                if (con.fetchRecords(checkQry, eId).isEmpty()) {
                    System.out.println("Error: Employee ID not found!");
                    eId = -1;
                }
            } else {
                System.out.println("Invalid input. Enter a number.");
                sc.nextLine();
            }
        }

        System.out.print("Enter Leave Type (Annual, Sick, Casual, Maternity, Unpaid): ");
        String lType = sc.nextLine();

        System.out.print("Enter Start Date (YYYY-MM-DD): ");
        String startDate = sc.nextLine();

        System.out.print("Enter End Date (YYYY-MM-DD): ");
        String endDate = sc.nextLine();

        System.out.print("Enter Reason for Leave: ");
        String reason = sc.nextLine();

        LocalDateTime now = LocalDateTime.now();
        String appliedDate = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        // Insert leave request (status = Pending, approved_date = NULL)
        String sql = "INSERT INTO tbl_leave_request (e_id, u_id, l_type, l_start_date, l_end_date, l_reason, l_status, l_applied_date, l_approved_date) " +
                     "VALUES (?, ?, ?, ?, ?, ?, 'Pending', ?, NULL)";
        con.addRecord(sql, eId, userId, lType, startDate, endDate, reason, appliedDate);

        int newLId = getLatestLeaveId(con);
        if (newLId > 0) {
            System.out.println("Leave request submitted successfully! Request ID: " + newLId);
        } else {
            System.err.println("ERROR: Failed to submit leave request.");
        }
    }

    // --- Shared Functions ---

    public static void viewUsers(config conf) {
        String query = "SELECT u_id, u_name, u_email, u_type, u_status FROM tbl_user";
        String[] headers = {"ID", "Name", "Email", "Role", "Status"};
        String[] columns = {"u_id", "u_name", "u_email", "u_type", "u_status"};
        conf.viewRecords(query, headers, columns);
    }

    public static void viewPendingLeaves(config conf) {
        String query = "SELECT L.l_id, E.e_name, L.l_type, L.l_start_date, L.l_end_date, L.l_reason, L.l_applied_date, U.u_name AS Requested_By " +
                       "FROM tbl_leave_request L " +
                       "JOIN tbl_employee E ON L.e_id = E.e_id " +
                       "JOIN tbl_user U ON L.u_id = U.u_id " +
                       "WHERE L.l_status = 'Pending'";

        String[] headers = {"L_ID", "Employee", "Type", "Start", "End", "Reason", "Applied On", "Requested By"};
        String[] columns = {"l_id", "e_name", "l_type", "l_start_date", "l_end_date", "l_reason", "l_applied_date", "Requested_By"};

        System.out.println("\n--- PENDING LEAVE REQUESTS ---");
        conf.viewRecords(query, headers, columns);
    }

    public static void approveOrRejectLeave(config con, Scanner sc) {
        System.out.println("\n--- APPROVE / REJECT LEAVE REQUEST ---");
        viewPendingLeaves(con);

        System.out.print("Enter Leave Request ID (l_id) to process (0 to cancel): ");
        int lId = sc.hasNextInt() ? sc.nextInt() : -1;
        sc.nextLine();

        if (lId <= 0) {
            System.out.println("Operation cancelled.");
            return;
        }

        System.out.print("Enter action (Approve / Reject): ");
        String action = sc.nextLine().trim();
        if (!action.equalsIgnoreCase("Approve") && !action.equalsIgnoreCase("Reject")) {
            System.out.println("Invalid action. Use 'Approve' or 'Reject'.");
            return;
        }

        String status = action.equalsIgnoreCase("Approve") ? "Approved" : "Rejected";
        String approvedDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        String sql = "UPDATE tbl_leave_request SET l_status = ?, l_approved_date = ? WHERE l_id = ?";
        int rows = con.updateRecord(sql, status, approvedDate, lId);

        if (rows > 0) {
            System.out.println("Leave request ID " + lId + " has been " + status + ".");
        } else {
            System.out.println("Failed to update leave request. ID may not exist.");
        }
    }

    // --- Main Method ---

    public static void main(String[] args) {
        config con = new config();
        con.connectDB();

        Scanner sc = new Scanner(System.in);
        char cont;

        do {
            System.out.println("\n===== EMPLOYEE LEAVE MANAGEMENT SYSTEM =====");
            System.out.println("1. Login");
            System.out.println("2. Register");
            System.out.println("3. Exit");
            System.out.print("Enter choice: ");
            int choice = sc.nextInt();
            sc.nextLine();

            switch (choice) {
                case 1:
                    System.out.print("Enter email: ");
                    String email = sc.next();
                    System.out.print("Enter password: ");
                    String pass = sc.next();

                    String loginQry = "SELECT * FROM tbl_user WHERE u_email = ? AND u_pass = ?";
                    List<Map<String, Object>> loginResult = con.fetchRecords(loginQry, email, pass);

                    if (loginResult.isEmpty()) {
                        System.out.println("INVALID CREDENTIALS");
                        break;
                    }

                    Map<String, Object> user = loginResult.get(0);
                    String status = user.get("u_status").toString();
                    String role = user.get("u_type").toString();
                    int userId = ((Number) user.get("u_id")).intValue();

                    if ("Pending".equalsIgnoreCase(status)) {
                        System.out.println("Account is PENDING. Contact Admin.");
                        break;
                    }

                    System.out.println("LOGIN SUCCESS! Welcome, " + user.get("u_name"));

                    switch (role) {
                        case "Admin":
                            System.out.println("\n--- ADMIN DASHBOARD ---");
                            System.out.println("1. Approve User Account");
                            System.out.println("2. Add Employee");
                            System.out.println("3. View All Employees");
                            System.out.println("4. View All Leave Requests");
                            System.out.println("5. Logout");
                            System.out.print("Choose: ");
                            int adminOpt = sc.nextInt();
                            sc.nextLine();

                            switch (adminOpt) {
                                case 1:
                                    viewUsers(con);
                                    System.out.print("Enter User ID to Approve: ");
                                    int uid = sc.nextInt();
                                    sc.nextLine();
                                    con.updateRecord("UPDATE tbl_user SET u_status = ? WHERE u_id = ?", "Approved", uid);
                                    break;
                                case 2:
                                    System.out.print("Enter Employee Name: ");
                                    String eName = sc.nextLine();
                                    System.out.print("Enter Department: ");
                                    String dept = sc.nextLine();
                                    System.out.print("Enter Position: ");
                                    String pos = sc.nextLine();
                                    con.addRecord("INSERT INTO tbl_employee (e_name, e_department, e_position) VALUES (?, ?, ?)", eName, dept, pos);
                                    break;
                                case 3:
                                    viewEmployees(con);
                                    break;
                                case 4:
                                    viewLeaveRequests(con);
                                    break;
                                case 5:
                                    System.out.println("Logged out.");
                                    break;
                                default:
                                    System.out.println("Invalid option.");
                            }
                            break;

                        case "HR":
                            System.out.println("\n--- HR DASHBOARD ---");
                            System.out.println("1. View All Leave Requests");
                            System.out.println("2. Approve/Reject Pending Leaves");
                            System.out.println("3. View Employees");
                            System.out.println("4. Logout");
                            System.out.print("Choose: ");
                            int hrOpt = sc.nextInt();
                            sc.nextLine();

                            switch (hrOpt) {
                                case 1:
                                    viewLeaveRequests(con);
                                    break;
                                case 2:
                                    approveOrRejectLeave(con, sc);
                                    break;
                                case 3:
                                    viewEmployees(con);
                                    break;
                                case 4:
                                    System.out.println("Logged out.");
                                    break;
                                default:
                                    System.out.println("Invalid option.");
                            }
                            break;

                        case "Employee":
                            System.out.println("\n--- EMPLOYEE DASHBOARD ---");
                            System.out.println("1. Apply for Leave");
                            System.out.println("2. View My Leave History");
                            System.out.println("3. Logout");
                            System.out.print("Choose: ");
                            int empOpt = sc.nextInt();
                            sc.nextLine();

                            switch (empOpt) {
                                case 1:
                                    addLeaveRequest(con, sc, userId);
                                    break;
                                case 2:
                                    String myLeaves = "SELECT l_id, l_type, l_start_date, l_end_date, l_status, l_applied_date, l_approved_date " +
                                                      "FROM tbl_leave_request WHERE u_id = ? ORDER BY l_applied_date DESC";
                                    String[] h = {"ID", "Type", "Start", "End", "Status", "Applied", "Processed"};
                                    String[] c = {"l_id", "l_type", "l_start_date", "l_end_date", "l_status", "l_applied_date", "l_approved_date"};
                                    conf.viewRecords(myLeaves, h, c, userId);
                                    break;
                                case 3:
                                    System.out.println("Logged out.");
                                    break;
                                default:
                                    System.out.println("Invalid option.");
                            }
                            break;

                        default:
                            System.out.println("Unknown role.");
                    }
                    break;

                case 2: // Register
                    System.out.print("Enter Full Name: ");
                    String name = sc.nextLine();
                    System.out.print("Enter Email: ");
                    String regEmail = sc.nextLine();

                    while (true) {
                        List<Map<String, Object>> check = con.fetchRecords("SELECT * FROM tbl_user WHERE u_email = ?", regEmail);
                        if (check.isEmpty()) break;
                        System.out.print("Email already exists. Try another: ");
                        regEmail = sc.nextLine();
                    }

                    System.out.print("Enter Role (1-Admin, 2-HR, 3-Employee): ");
                    int roleNum = sc.nextInt();
                    sc.nextLine();
                    while (roleNum < 1 || roleNum > 3) {
                        System.out.print("Invalid. Choose 1–3: ");
                        roleNum = sc.nextInt();
                        sc.nextLine();
                    }
                    String[] roles = {"", "Admin", "HR", "Employee"};
                    String userRole = roles[roleNum];

                    System.out.print("Enter Password: ");
                    String regPass = sc.nextLine();

                    con.addRecord("INSERT INTO tbl_user (u_name, u_email, u_type, u_status, u_pass) VALUES (?, ?, ?, ?, ?)",
                            name, regEmail, userRole, "Pending", regPass);
                    System.out.println("Registration successful! Awaiting Admin approval.");
                    break;

                case 3:
                    System.out.println("Thank you! System closed.");
                    System.exit(0);
                    break;

                default:
                    System.out.println("Invalid choice.");
            }

            System.out.print("Continue? (Y/N): ");
            cont = sc.next().charAt(0);
            sc.nextLine();

        } while (cont == 'Y' || cont == 'y');

        sc.close();
    }

   
}


    
}
