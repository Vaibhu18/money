package com.moneymanager.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.properties.mail.smtp.from}")
    private String fromEmail;

    public void sendEmail(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    public void sendEmailWithAttachment(String to, String subject, String htmlBody, byte[] attachment, String filename) throws MessagingException {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        try {
            helper.setFrom(fromEmail, "Money Manager");
        } catch (UnsupportedEncodingException e) {
            helper.setFrom(fromEmail);
        }
        helper.setTo(to);
        helper.setSubject(subject);
        helper.setText(htmlBody, true);
        helper.addAttachment(
                filename,
                new ByteArrayResource(attachment),
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        );
        mailSender.send(message);
    }

    // Existing overload (keeps EmailController.java working as-is)
    public String buildReportEmailHtml(String fullName, String reportType, String monthYear,
                                       int count, BigDecimal totalAmount,
                                       String accentColor, String badgeBg, String fileName) {
        return buildReportEmailHtml(fullName, null, false, reportType, monthYear, count, totalAmount, accentColor, badgeBg, fileName);
    }

    // New overload supporting friend/shared reports
    public String buildReportEmailHtml(String senderName, String recipientName, boolean isShared,
                                       String reportType, String monthYear,
                                       int count, BigDecimal totalAmount,
                                       String accentColor, String badgeBg, String fileName) {
        String owner = (senderName != null && !senderName.isBlank()) ? senderName : "A Money Manager user";
        String formattedTotal = String.format("%,.2f", totalAmount);

        String greeting;
        String introParagraph;

        if (isShared) {
            String friend = (recipientName != null && !recipientName.isBlank()) ? recipientName : "there";
            greeting = "Hello " + friend + ",";
            introParagraph = String.format(
                    "This is the <strong>%s Report</strong> of <strong>%s</strong> for <strong>%s</strong>. "
                            + "We've attached the complete Excel spreadsheet (<code>%s</code>) to this email for your review.",
                    reportType, owner, monthYear, fileName
            );
        } else {
            greeting = "Hi " + owner + ",";
            introParagraph = String.format(
                    "Your <strong>%s Report</strong> for <strong>%s</strong> is ready. "
                            + "We've attached the complete Excel spreadsheet (<code>%s</code>) to this email for your records.",
                    reportType, monthYear, fileName
            );
        }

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
                            %s
                          </h2>
                          <p style="margin:0 0 24px 0; font-size:15px; line-height:1.6; color:#475569;">
                            %s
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
                            Tip: Open the attached <strong>%s</strong> file in Microsoft Excel or Google Sheets to filter, sort, or archive these entries.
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
                greeting,
                introParagraph,
                badgeBg,
                reportType,
                accentColor,
                formattedTotal,
                count,
                fileName
        );
    }
}