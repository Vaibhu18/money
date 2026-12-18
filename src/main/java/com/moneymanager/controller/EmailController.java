package com.moneymanager.controller;

import com.moneymanager.dto.ExpenseDTO;
import com.moneymanager.dto.IncomeDTO;
import com.moneymanager.entity.ProfileEntity;
import com.moneymanager.service.EmailService;
import com.moneymanager.service.ExcelService;
import com.moneymanager.service.ExpenseService;
import com.moneymanager.service.IncomeService;
import com.moneymanager.service.ProfileService;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("/email")
@RequiredArgsConstructor
public class EmailController {

    private final ExcelService excelService;
    private final IncomeService incomeService;
    private final ExpenseService expenseService;
    private final EmailService emailService;
    private final ProfileService profileService;

    @GetMapping("/income-excel")
    public ResponseEntity<Void> emailIncomeExcel() throws IOException, MessagingException {
        ProfileEntity profile = profileService.getCurrentProfile();
        List<IncomeDTO> incomes = incomeService.getCurrentMonthIncomesForCurrentUser();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        excelService.writeIncomesToExcel(baos, incomes);

        BigDecimal total = incomes.stream()
                .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String monthYear = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"));
        String htmlBody = buildReportEmailHtml(
                profile.getFullName(),
                "Income",
                monthYear,
                incomes.size(),
                total,
                "#059669", // emerald green
                "#ecfdf5",
                "income.xlsx"
        );

        emailService.sendEmailWithAttachment(
                profile.getEmail(),
                "Your Income Report — " + monthYear + " | Money Manager",
                htmlBody,
                baos.toByteArray(),
                "income.xlsx"
        );
        return ResponseEntity.ok(null);
    }

    @GetMapping("/expense-excel")
    public ResponseEntity<Void> emailExpenseExcel() throws IOException, MessagingException {
        ProfileEntity profile = profileService.getCurrentProfile();
        List<ExpenseDTO> expenses = expenseService.getCurrentMonthExpensesForCurrentUser();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        excelService.writeExpensesToExcel(baos, expenses);

        BigDecimal total = expenses.stream()
                .map(e -> e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String monthYear = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"));
        String htmlBody = buildReportEmailHtml(
                profile.getFullName(),
                "Expense",
                monthYear,
                expenses.size(),
                total,
                "#dc2626", // red
                "#fef2f2",
                "expense.xlsx"
        );

        emailService.sendEmailWithAttachment(
                profile.getEmail(),
                "Your Expense Report — " + monthYear + " | Money Manager",
                htmlBody,
                baos.toByteArray(),
                "expense.xlsx"
        );
        return ResponseEntity.ok(null);
    }

    private String buildReportEmailHtml(String fullName, String reportType, String monthYear,
                                        int count, BigDecimal totalAmount,
                                        String accentColor, String badgeBg, String fileName) {
        String name = (fullName != null && !fullName.isBlank()) ? fullName : "there";
        String formattedTotal = String.format("%,.2f", totalAmount);

        return """
            <!DOCTYPE html>
            <html>
            <body style="margin:0; padding:0; background-color:#f4f6f9; font-family:'Segoe UI', Arial, sans-serif;">
              <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f9; padding:32px 16px;">
                <tr>
                  <td align="center">
                    <table width="600" cellpadding="0" cellspacing="0" style="max-width:600px; width:100%%; background-color:#ffffff; border-radius:14px; overflow:hidden; box-shadow:0 6px 24px rgba(15,23,42,0.08);">
                      
                      <!-- Header -->
                      <tr>
                        <td style="background:linear-gradient(135deg, #6d28d9 0%%, #4c1d95 100%%); padding:28px 32px; text-align:left;">
                          <div style="font-size:20px; font-weight:800; letter-spacing:0.8px; color:#ffffff;">
                            MONEY <span style="color:#00DC7A;">MANAGER</span>
                          </div>
                          <div style="font-size:13px; color:#ddd6fe; margin-top:4px;">
                            Monthly Financial Statement • %s
                          </div>
                        </td>
                      </tr>

                      <!-- Body -->
                      <tr>
                        <td style="padding:32px;">
                          <h2 style="margin:0 0 12px 0; font-size:20px; color:#0f172a;">
                            Hi %s,
                          </h2>
                          <p style="margin:0 0 24px 0; font-size:15px; line-height:1.6; color:#475569;">
                            Your <strong>%s Report</strong> for <strong>%s</strong> is ready. We've attached the complete Excel spreadsheet (<code>%s</code>) to this email for your records.
                          </p>

                          <!-- Summary Card -->
                          <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:%s; border:1px solid #e2e8f0; border-radius:12px; margin-bottom:24px;">
                            <tr>
                              <td style="padding:20px 24px; width:50%%; border-right:1px solid #e2e8f0;">
                                <div style="font-size:12px; text-transform:uppercase; letter-spacing:0.6px; color:#64748b; font-weight:600;">
                                  Total %s
                                </div>
                                <div style="font-size:24px; font-weight:800; color:%s; margin-top:6px;">
                                  &#8377;%s
                                </div>
                              </td>
                              <td style="padding:20px 24px; width:50%%;">
                                <div style="font-size:12px; text-transform:uppercase; letter-spacing:0.6px; color:#64748b; font-weight:600;">
                                  Transactions
                                </div>
                                <div style="font-size:24px; font-weight:800; color:#0f172a; margin-top:6px;">
                                  %d
                                </div>
                              </td>
                            </tr>
                          </table>

                          <p style="margin:0; font-size:13px; line-height:1.6; color:#64748b;">
                            Tip: Open the attached <strong>%s</strong> file in Microsoft Excel or Google Sheets to filter, sort, or archive your monthly entries.
                          </p>
                        </td>
                      </tr>

                      <!-- Footer -->
                      <tr>
                        <td style="background-color:#f8fafc; padding:18px 32px; border-top:1px solid #e2e8f0; text-align:center;">
                          <p style="margin:0; font-size:12px; color:#94a3b8;">
                            Sent automatically by <strong>Money Manager</strong> • Track smarter, save better.
                          </p>
                        </td>
                      </tr>

                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """.formatted(
                monthYear,
                name,
                reportType,
                monthYear,
                fileName,
                badgeBg,
                reportType,
                accentColor,
                formattedTotal,
                count,
                fileName
        );
    }
}