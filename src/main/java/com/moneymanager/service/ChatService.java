package com.moneymanager.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moneymanager.dto.*;
import com.moneymanager.entity.ProfileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ExpenseService expenseService;
    private final IncomeService incomeService;
    private final CategoryService categoryService;
    private final ExcelService excelService;
    private final EmailService emailService;
    private final ProfileService profileService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${gemini.api.key:}")
    private String geminiApiKey;

    private static final String EMOJI_BASE = "https://cdn.jsdelivr.net/npm/emoji-datasource-apple/img/apple/64/";

    private static final Map<String, String> ICON_MAP = Map.ofEntries(
            Map.entry("food", EMOJI_BASE + "1f354.png"),
            Map.entry("coffee", EMOJI_BASE + "2615.png"),
            Map.entry("groceries", EMOJI_BASE + "1f6d2.png"),
            Map.entry("shopping", EMOJI_BASE + "1f45c.png"),
            Map.entry("transport", EMOJI_BASE + "1f697.png"),
            Map.entry("fuel", EMOJI_BASE + "26fd.png"),
            Map.entry("bills", EMOJI_BASE + "1f4a1.png"),
            Map.entry("rent", EMOJI_BASE + "1f3e0.png"),
            Map.entry("entertainment", EMOJI_BASE + "1f3ac.png"),
            Map.entry("health", EMOJI_BASE + "1f48a.png"),
            Map.entry("education", EMOJI_BASE + "1f4da.png"),
            Map.entry("travel", EMOJI_BASE + "1f9f3.png"),
            Map.entry("gift", EMOJI_BASE + "1f381.png"),
            Map.entry("salary", EMOJI_BASE + "1f4b5.png"),
            Map.entry("freelance", EMOJI_BASE + "1f4bb.png"),
            Map.entry("investment", EMOJI_BASE + "1f4c8.png"),
            Map.entry("business", EMOJI_BASE + "1f4bc.png"),
            Map.entry("other_expense", EMOJI_BASE + "1f4b8.png"),
            Map.entry("other_income", EMOJI_BASE + "1f4b0.png")
    );

    public ChatResponseDTO processMessage(String userMessage) {
        if (geminiApiKey == null || geminiApiKey.isBlank() || geminiApiKey.contains("YOUR_")) {
            return new ChatResponseDTO("Gemini API key is not configured.", false);
        }

        try {
            List<CategoryDTO> categories = categoryService.getCategoriesForCurrentUser();
            String categoryList = categories.stream()
                    .map(c -> String.format("{id: %d, name: \"%s\", type: \"%s\"}", c.getId(), c.getName(), c.getType()))
                    .collect(Collectors.joining(", "));

            String prompt = """
                You are a financial assistant for the Money Manager app.
                Today's date is %s.
                User's available categories: [%s].

                Analyze the user's message: "%s"

                Return ONLY a valid JSON object in this exact format:
                {
                  "action": "ADD_EXPENSE" | "ADD_INCOME" | "EMAIL_EXPENSE_REPORT" | "EMAIL_INCOME_REPORT" | "DOWNLOAD_EXPENSE_REPORT" | "DOWNLOAD_INCOME_REPORT" | "GET_BALANCE" | "CHAT",
                  "name": "short title of transaction",
                  "amount": 0,
                  "categoryId": null,
                  "categoryName": "Best category name (e.g. Food, Travel, Salary)",
                  "iconKey": "food",
                  "recipientEmail": null,
                  "recipientName": null,
                  "date": "YYYY-MM-DD",
                  "startDate": "YYYY-MM-DD",
                  "endDate": "YYYY-MM-DD",
                  "periodLabel": "this month",
                  "reply": "friendly short response to the user"
                }

                Rules:
                - Pick "iconKey" ONLY from: ["food","coffee","groceries","shopping","transport","fuel","bills","rent","entertainment","health","education","travel","gift","salary","freelance","investment","business","other_expense","other_income"].
                - For ADD_EXPENSE or ADD_INCOME: match categoryId from the available list if a suitable one exists; if NOT, set categoryId to null and provide a clean "categoryName" so the app can auto-create it.
                - If the user asks to email/mail their expense or income report, use EMAIL_EXPENSE_REPORT or EMAIL_INCOME_REPORT.
                - If the user specifies an email address (e.g. "send expense report to test@gmail.com"), extract it into "recipientEmail". Otherwise, set "recipientEmail" to null.
                - If the user mentions the recipient's name (e.g. "send my income report to Rahul at rahul@gmail.com"), extract it into "recipientName". Otherwise, set "recipientName" to null.
                - If the user asks to save/download their expense or income report, use DOWNLOAD_EXPENSE_REPORT or DOWNLOAD_INCOME_REPORT.
                - IMPORTANT: Whenever the user asks about their balance, remaining balance, total income, total expense, or spending summary for ANY timeframe (today, yesterday, last 7 days, this month, this year, etc.), you MUST set "action" to "GET_BALANCE" and fill "startDate", "endDate" (YYYY-MM-DD), and "periodLabel". NEVER set action to "CHAT" and NEVER tell the user to check the Dashboard or Reports tab.
                """.formatted(LocalDate.now(), categoryList, userMessage);

            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + geminiApiKey.trim();
            Map<String, Object> requestBody = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of("responseMimeType", "application/json")
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
            JsonNode root = objectMapper.readTree(response.getBody());
            String aiText = root.path("candidates").get(0)
                    .path("content").path("parts").get(0)
                    .path("text").asText().trim();

            JsonNode parsed = objectMapper.readTree(aiText);
            String action = parsed.path("action").asText("CHAT");
            String reply = parsed.path("reply").asText("Done!");
            long categoryId = parsed.path("categoryId").asLong(0);
            String categoryName = parsed.path("categoryName").asText("General");
            String iconKey = parsed.path("iconKey").asText("").toLowerCase();

            String recipientEmail = parsed.path("recipientEmail").isMissingNode() || parsed.path("recipientEmail").isNull()
                    ? null
                    : parsed.path("recipientEmail").asText().trim();
            String recipientName = parsed.path("recipientName").isMissingNode() || parsed.path("recipientName").isNull()
                    ? null
                    : parsed.path("recipientName").asText().trim();

            switch (action) {
                case "ADD_EXPENSE" -> {
                    String resolvedIcon = ICON_MAP.getOrDefault(iconKey, ICON_MAP.get("other_expense"));
                    if (categoryId == 0) {
                        categoryId = createMissingCategory(categoryName, "expense", resolvedIcon);
                    }
                    ExpenseDTO dto = new ExpenseDTO();
                    dto.setName(parsed.path("name").asText("Expense"));
                    dto.setAmount(new BigDecimal(parsed.path("amount").asText("0")));
                    dto.setCategoryId(categoryId);
                    dto.setDate(LocalDate.parse(parsed.path("date").asText(LocalDate.now().toString())));
                    dto.setIcon(resolvedIcon);
                    expenseService.addExpense(dto);
                    return new ChatResponseDTO(reply, true);
                }

                case "ADD_INCOME" -> {
                    String resolvedIcon = ICON_MAP.getOrDefault(iconKey, ICON_MAP.get("other_income"));
                    if (categoryId == 0) {
                        categoryId = createMissingCategory(categoryName, "income", resolvedIcon);
                    }
                    IncomeDTO dto = new IncomeDTO();
                    dto.setName(parsed.path("name").asText("Income"));
                    dto.setAmount(new BigDecimal(parsed.path("amount").asText("0")));
                    dto.setCategoryId(categoryId);
                    dto.setDate(LocalDate.parse(parsed.path("date").asText(LocalDate.now().toString())));
                    dto.setIcon(resolvedIcon);
                    incomeService.addIncome(dto);
                    return new ChatResponseDTO(reply, true);
                }

                case "EMAIL_EXPENSE_REPORT" -> {
                    ProfileEntity profile = profileService.getCurrentProfile();
                    String targetEmail = (recipientEmail != null && recipientEmail.contains("@"))
                            ? recipientEmail
                            : profile.getEmail();
                    boolean isShared = !targetEmail.equalsIgnoreCase(profile.getEmail());

                    List<ExpenseDTO> expenses = expenseService.getCurrentMonthExpensesForCurrentUser();
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    excelService.writeExpensesToExcel(baos, expenses);

                    BigDecimal total = expenses.stream()
                            .map(e -> e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    String monthYear = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"));
                    String htmlBody = emailService.buildReportEmailHtml(
                            profile.getFullName(),
                            recipientName,
                            isShared,
                            "Expense",
                            monthYear,
                            expenses.size(),
                            total,
                            "#dc2626",
                            "#fef2f2",
                            "expense.xlsx"
                    );

                    String subject = isShared
                            ? profile.getFullName() + "'s Expense Report — " + monthYear + " | Money Manager"
                            : "Your Expense Report — " + monthYear + " | Money Manager";

                    emailService.sendEmailWithAttachment(
                            targetEmail,
                            subject,
                            htmlBody,
                            baos.toByteArray(),
                            "expense.xlsx"
                    );
                    return new ChatResponseDTO("I've sent your Expense Report to " + targetEmail + "!", false);
                }

                case "EMAIL_INCOME_REPORT" -> {
                    ProfileEntity profile = profileService.getCurrentProfile();
                    String targetEmail = (recipientEmail != null && recipientEmail.contains("@"))
                            ? recipientEmail
                            : profile.getEmail();
                    boolean isShared = !targetEmail.equalsIgnoreCase(profile.getEmail());

                    List<IncomeDTO> incomes = incomeService.getCurrentMonthIncomesForCurrentUser();
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    excelService.writeIncomesToExcel(baos, incomes);

                    BigDecimal total = incomes.stream()
                            .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    String monthYear = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"));
                    String htmlBody = emailService.buildReportEmailHtml(
                            profile.getFullName(),
                            recipientName,
                            isShared,
                            "Income",
                            monthYear,
                            incomes.size(),
                            total,
                            "#059669",
                            "#ecfdf5",
                            "income.xlsx"
                    );

                    String subject = isShared
                            ? profile.getFullName() + "'s Income Report — " + monthYear + " | Money Manager"
                            : "Your Income Report — " + monthYear + " | Money Manager";

                    emailService.sendEmailWithAttachment(
                            targetEmail,
                            subject,
                            htmlBody,
                            baos.toByteArray(),
                            "income.xlsx"
                    );
                    return new ChatResponseDTO("I've sent your Income Report to " + targetEmail + "!", false);
                }

                case "DOWNLOAD_EXPENSE_REPORT" -> {
                    return new ChatResponseDTO("Downloading your Expense Report now...", false, "EXPENSE_EXCEL");
                }

                case "DOWNLOAD_INCOME_REPORT" -> {
                    return new ChatResponseDTO("Downloading your Income Report now...", false, "INCOME_EXCEL");
                }

                case "GET_BALANCE" -> {
                    LocalDate start = LocalDate.parse(parsed.path("startDate").asText(LocalDate.now().withDayOfMonth(1).toString()));
                    LocalDate end = LocalDate.parse(parsed.path("endDate").asText(LocalDate.now().toString()));
                    String periodLabel = parsed.path("periodLabel").asText("the selected period");

                    List<IncomeDTO> incomes = incomeService.filterIncomes(start, end, "", Sort.unsorted());
                    List<ExpenseDTO> expenses = expenseService.filterExpenses(start, end, "", Sort.unsorted());

                    BigDecimal totalIncome = incomes.stream()
                            .map(i -> i.getAmount() != null ? i.getAmount() : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal totalExpense = expenses.stream()
                            .map(e -> e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal balance = totalIncome.subtract(totalExpense);

                    String summary = String.format(
                            "Here is your summary for %s (%s to %s):\n• Total Income: ₹%,.2f\n• Total Expense: ₹%,.2f\n• Remaining Balance: ₹%,.2f",
                            periodLabel, start, end, totalIncome, totalExpense, balance
                    );
                    return new ChatResponseDTO(summary, false);
                }

                default -> {
                    return new ChatResponseDTO(reply, false);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
            return new ChatResponseDTO("Error: " + e.getMessage(), false);
        }
    }

    private Long createMissingCategory(String name, String type, String icon) {
        CategoryDTO newCategory = new CategoryDTO();
        newCategory.setName(name);
        newCategory.setType(type);
        newCategory.setIcon(icon);
        CategoryDTO saved = categoryService.saveCategory(newCategory);
        return saved.getId();
    }
}