package com.example.demo.service;

import com.example.demo.model.*;
import in.sp.main.service.SimplePdfExportService;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generates real PDF-1.4 documents (Agreements, GST Invoices, Credit Notes, Payment Receipts,
 * Actor Payment Advices, Ledgers, Filtered Transaction History, Monthly Tax Summary) and ZIP bundles
 * using the existing pure-Java SimplePdfExportService.
 */
@Service
public class FaceRequestDocumentPdfService {

    private final SimplePdfExportService pdfExportService;

    public FaceRequestDocumentPdfService(SimplePdfExportService pdfExportService) {
        this.pdfExportService = pdfExportService;
    }

    public byte[] buildAgreementPdf(Agreement agr, FaceRequest fr) {
        List<SimplePdfExportService.PdfSection> sections = new ArrayList<>();
        sections.add(new SimplePdfExportService.PdfSection("Legal Disclaimer", List.of(
                agr.getDisclaimer(),
                "Agreement Code: " + nvl(agr.getAgreementCode()) + " | Status: " + nvl(agr.getStatus())
                        + " | Read-Only Locked: " + (agr.isReadOnlyLocked() ? "YES" : "NO")
        )));
        sections.add(new SimplePdfExportService.PdfSection("1. Face Request & Parties", List.of(
                "Face Request Ref : " + (fr != null ? nvl(fr.getRequestCode()) : "#" + agr.getFaceRequestId()),
                "Project          : " + (fr != null ? nvl(fr.getProjectName()) + " (" + nvl(fr.getProjectType()) + ")" : "-"),
                "Production House : " + (fr != null && fr.getProductionHouse() != null ? nvl(fr.getProductionHouse().getCompanyName()) : "-"),
                "Casting Company  : " + (fr != null && fr.getCastingCompany() != null ? nvl(fr.getCastingCompany().getCompanyName()) : "-"),
                "Template Used    : " + nvl(agr.getTemplateName()) + " (Version " + agr.getTemplateVersion() + ")"
        )));
        sections.add(new SimplePdfExportService.PdfSection("2. Fee, Timelines & Tax Terms", List.of(
                "Casting Service Fee : " + ("FIXED".equalsIgnoreCase(agr.getFeeType())
                        ? "INR " + fmt(agr.getFeeValue()) + " Fixed"
                        : fmt(agr.getFeeValue()) + "% of Total Actor Advances"),
                "PH Payment Timeline : Due within " + agr.getPaymentDueDays() + " days from Payment Request date",
                "Actor Payout Window : Casting Company must pay actors within " + agr.getActorPayoutDays() + " days after receipt confirmation",
                "GST on Service Fee  : " + fmt(agr.getGstRatePercent()) + "% (CGST+SGST intra-state or IGST inter-state)",
                "TDS on Actor Pay    : " + fmt(agr.getTdsRatePercent()) + "% subject to Admin Tax Settings & threshold rules"
        )));
        sections.add(new SimplePdfExportService.PdfSection("3. Cancellation & Refund Schedule", List.of(
                "a) PH cancels before actors booked: " + fmt(agr.getBeforeBookingAdvanceRefundPercent()) + "% of Advances, " + fmt(agr.getBeforeBookingServiceFeeRefundPercent()) + "% of Service Fee refunded.",
                "b) PH cancels after actors accept  : " + fmt(agr.getAfterAcceptActorAdvanceRefundPercent()) + "% of accepted Advances, " + fmt(agr.getAfterAcceptBalanceRefundPercent()) + "% of unallocated balance refunded.",
                "c) Actor drops out                 : Casting Company arranges a replacement or refunds that actor's advance.",
                "d) Late actor payout by Casting Co.: Automatically marked OVERDUE and escalated to Production House & Admin."
        )));
        if (agr.getTermsSnapshotText() != null && !agr.getTermsSnapshotText().isBlank()) {
            sections.add(new SimplePdfExportService.PdfSection("4. Full Snapshot Clauses", List.of(agr.getTermsSnapshotText())));
        }
        sections.add(new SimplePdfExportService.PdfSection("5. Digital Acceptance Record", List.of(
                "Production House Accepted : " + (agr.isPhAccepted()
                        ? "YES by " + nvl(agr.getPhAcceptedByName()) + " at " + nvlDate(agr.getPhAcceptedAt())
                        : "PENDING"),
                "Casting Company Accepted  : " + (agr.isCcAccepted()
                        ? "YES by " + nvl(agr.getCcAcceptedByName()) + " at " + nvlDate(agr.getCcAcceptedAt())
                        : "PENDING")
        )));
        return pdfExportService.buildReportPdf(
                "CASTING & ESCROW SERVICES AGREEMENT (" + nvl(agr.getAgreementCode()) + ")",
                "Entertainment World Face Request Workflow",
                sections
        );
    }

    public byte[] buildInvoicePdf(Invoice inv, FaceRequest fr) {
        List<SimplePdfExportService.PdfSection> sections = new ArrayList<>();
        sections.add(new SimplePdfExportService.PdfSection("Invoice Metadata (Immutable Record)", List.of(
                "Invoice Number   : " + nvl(inv.getInvoiceNumber()),
                "Status           : " + nvl(inv.getStatus()),
                "Issued At        : " + nvlDate(inv.getIssuedAt()),
                "Face Request Ref : " + (fr != null ? nvl(fr.getRequestCode()) + " (" + nvl(fr.getProjectName()) + ")" : "#" + inv.getFaceRequestId())
        )));
        sections.add(new SimplePdfExportService.PdfSection("Supplier (Casting Company)", List.of(
                "Company Name : " + nvl(inv.getCastingCompanyName()),
                "Address      : " + nvl(inv.getCastingCompanyAddress()) + " | State: " + nvl(inv.getCastingCompanyState()),
                "GSTIN        : " + nonEmpty(inv.getCastingCompanyGstin(), "Unregistered / Pending"),
                "PAN          : " + nonEmpty(inv.getCastingCompanyPan(), "N/A")
        )));
        sections.add(new SimplePdfExportService.PdfSection("Recipient (Production House)", List.of(
                "Production House : " + nvl(inv.getProductionHouseName()),
                "Address          : " + nvl(inv.getProductionHouseAddress()) + " | State: " + nvl(inv.getProductionHouseState()),
                "GSTIN            : " + nonEmpty(inv.getProductionHouseGstin(), "Unregistered / N/A")
        )));
        List<String> lines = new ArrayList<>();
        lines.add("1. Actor Advances Escrow (Pass-Through Reimbursable - Not Casting Income) : INR " + fmt(inv.getActorAdvancesPassThrough()));
        lines.add("2. Casting Service Fee                                                   : INR " + fmt(inv.getServiceFeeAmount()));
        if ("IGST".equalsIgnoreCase(inv.getGstSupplyType())) {
            lines.add("3. IGST @ " + fmt(inv.getGstRatePercent()) + "% on Service Fee (Inter-State)                : INR " + fmt(inv.getIgstAmount()));
        } else {
            BigDecimal halfRate = inv.getGstRatePercent().divide(new BigDecimal("2"));
            lines.add("3a. CGST @ " + fmt(halfRate) + "% on Service Fee                                  : INR " + fmt(inv.getCgstAmount()));
            lines.add("3b. SGST @ " + fmt(halfRate) + "% on Service Fee                                  : INR " + fmt(inv.getSgstAmount()));
        }
        lines.add("------------------------------------------------------------------------------------");
        lines.add("TOTAL INVOICE PAYABLE & SETTLED                                          : INR " + fmt(inv.getTotalAmount()));
        sections.add(new SimplePdfExportService.PdfSection("Line Items & Tax Breakdown", lines));
        sections.add(new SimplePdfExportService.PdfSection("Razorpay / Settlement Reference", List.of(
                "Payment Method     : " + nvl(inv.getPaymentMethod()),
                "Razorpay Payment ID: " + nonEmpty(inv.getRazorpayPaymentId(), "Offline Verified"),
                "Razorpay Order ID  : " + nonEmpty(inv.getRazorpayOrderId(), "-"),
                "Payment Date       : " + nvlDate(inv.getPaymentDate()),
                "Note: This invoice is immutable. Adjustments are issued solely via linked Credit Notes."
        )));
        return pdfExportService.buildReportPdf(
                "TAX INVOICE - " + nvl(inv.getInvoiceNumber()),
                "Entertainment World Production House Billing",
                sections
        );
    }

    public byte[] buildPaymentReceiptPdf(
            String receiptRef,
            PaymentRequest pr,
            RazorpayPaymentTransaction rzpTx,
            FaceRequest fr,
            ProductionHouse ph,
            String ccName
    ) {
        String method = rzpTx != null ? nonEmpty(rzpTx.getPaymentMethod(), pr.getLatestPaymentMethod()) : nonEmpty(pr.getOfflineMethod(), pr.getPaymentChannel());
        String payId = rzpTx != null ? nonEmpty(rzpTx.getRazorpayPaymentId(), rzpTx.getInternalTxnRef()) : nonEmpty(pr.getOfflineReferenceNo(), pr.getPaymentRequestCode());
        String orderId = rzpTx != null ? nonEmpty(rzpTx.getRazorpayOrderId(), "-") : "OFFLINE";
        String status = rzpTx != null ? nvl(rzpTx.getStatus()) : nvl(pr.getStatus());

        List<SimplePdfExportService.PdfSection> sections = List.of(
                new SimplePdfExportService.PdfSection("Payment Receipt Details", List.of(
                        "Receipt Ref       : " + nvl(receiptRef),
                        "Payment Request   : " + nvl(pr.getPaymentRequestCode()),
                        "Face Request      : " + (fr != null ? nvl(fr.getRequestCode()) + " - " + nvl(fr.getProjectName()) : "#" + pr.getFaceRequestId()),
                        "Production House  : " + (ph != null ? nvl(ph.getCompanyName()) : "-"),
                        "Casting Company   : " + nvl(ccName),
                        "Payment Status    : " + status
                )),
                new SimplePdfExportService.PdfSection("Transaction & Breakdown", List.of(
                        "Gateway Order ID  : " + orderId,
                        "Payment / UTR ID  : " + payId,
                        "Payment Method    : " + method,
                        "Actor Advances    : INR " + fmt(pr.getActorAdvancesTotal()),
                        "Casting ServiceFee: INR " + fmt(pr.getServiceFeeAmount()),
                        "GST (" + fmt(pr.getGstRatePercent()) + "%)      : INR " + fmt(pr.getGstAmount()),
                        "Total Amount Paid : INR " + fmt(rzpTx != null ? rzpTx.getAmountInr() : pr.getTotalPayableAmount())
                ))
        );
        return pdfExportService.buildReportPdf(
                "PAYMENT RECEIPT - " + nvl(receiptRef),
                "Entertainment World Escrow & Settlement Confirmation",
                sections
        );
    }

    public byte[] buildCreditNotePdf(CreditNote cn, Refund refund, FaceRequest fr, ProductionHouse ph, String ccName) {
        List<SimplePdfExportService.PdfSection> sections = List.of(
                new SimplePdfExportService.PdfSection("Credit Note Reference", List.of(
                        "Credit Note No.   : " + nvl(cn.getCreditNoteNumber()),
                        "Original Invoice  : " + nonEmpty(cn.getInvoiceNumber(), "N/A"),
                        "Refund Ref        : " + (refund != null ? nvl(refund.getRefundCode()) : "#" + cn.getRefundId()),
                        "Face Request      : " + (fr != null ? nvl(fr.getRequestCode()) + " - " + nvl(fr.getProjectName()) : "#" + cn.getFaceRequestId()),
                        "Production House  : " + (ph != null ? nvl(ph.getCompanyName()) : "-"),
                        "Casting Company   : " + nvl(ccName),
                        "Issued At         : " + nvlDate(cn.getIssuedAt())
                )),
                new SimplePdfExportService.PdfSection("Credit Breakdown", List.of(
                        "Refund Reason            : " + nvl(cn.getReason()),
                        "Refund Channel           : " + (refund != null ? nvl(refund.getChannel()) : "-"),
                        "Gateway Refund / Ref ID  : " + (refund != null ? nonEmpty(refund.getRazorpayRefundId(), refund.getManualRefundReference()) : "-"),
                        "Refund Status            : " + (refund != null ? nvl(refund.getStatus()) : "PROCESSED"),
                        "Actor Advances Refunded  : INR " + fmt(cn.getAdvanceRefundAmount()),
                        "Service Fee Credited     : INR " + fmt(cn.getServiceFeeRefundAmount()),
                        "GST Credited             : INR " + fmt(cn.getGstRefundAmount()),
                        "TOTAL CREDIT AMOUNT      : INR " + fmt(cn.getTotalCreditAmount())
                ))
        );
        return pdfExportService.buildReportPdf(
                "CREDIT NOTE - " + nvl(cn.getCreditNoteNumber()),
                "Linked to Invoice " + nonEmpty(cn.getInvoiceNumber(), "-"),
                sections
        );
    }

    public byte[] buildPaymentAdvicePdf(PaymentAdvice pa, FaceRequest fr, String ccName) {
        List<SimplePdfExportService.PdfSection> sections = List.of(
                new SimplePdfExportService.PdfSection("Actor Payment Advice", List.of(
                        "Advice Number    : " + nvl(pa.getAdviceNumber()),
                        "Face Request     : " + (fr != null ? nvl(fr.getRequestCode()) + " - " + nvl(fr.getProjectName()) : "#" + pa.getFaceRequestId()),
                        "Paid By Studio   : " + nvl(ccName),
                        "Payee (Actor)    : " + nvl(pa.getActorName()),
                        "Actor PAN        : " + nonEmpty(pa.getMaskedPan(), "Not Provided"),
                        "Destination Acct : " + nonEmpty(pa.getMaskedDestination(), "Manual / Offline"),
                        "Payment Date     : " + (pa.getPaymentDate() != null ? pa.getPaymentDate().toString() : "-")
                )),
                new SimplePdfExportService.PdfSection("Advance & TDS Computation", List.of(
                        "Gross Advance Amount : INR " + fmt(pa.getGrossAmount()),
                        "TDS Deducted (" + fmt(pa.getTdsRatePercent()) + "%) : INR " + fmt(pa.getTdsAmount()),
                        "Net Paid to Actor    : INR " + fmt(pa.getNetPaidAmount()),
                        "Payment Method       : " + nvl(pa.getPaymentMethod()),
                        "Transaction Ref/UTR  : " + nonEmpty(pa.getTransactionRef(), "-")
                ))
        );
        return pdfExportService.buildReportPdf(
                "ACTOR PAYMENT ADVICE - " + nvl(pa.getAdviceNumber()),
                "Tax settings must be confirmed with your accountant before going live.",
                sections
        );
    }

    public byte[] buildLedgerPdf(FaceRequest fr, Map<String, Object> summary, List<LedgerEntry> entries) {
        List<String> sumLines = List.of(
                "Received from Production House : INR " + fmtObj(summary.get("receivedFromProductionHouse")),
                "Service Fee Component          : INR " + fmtObj(summary.get("serviceFeeCollected")),
                "GST Collected                  : INR " + fmtObj(summary.get("gstCollected")),
                "Total Advances Paid to Actors  : INR " + fmtObj(summary.get("totalPaidToActorsGross")),
                "Total TDS Deducted             : INR " + fmtObj(summary.get("totalTdsDeducted")),
                "Net Paid Out to Actors         : INR " + fmtObj(summary.get("totalPaidToActorsNet")),
                "Total Refunded to PH           : INR " + fmtObj(summary.get("totalRefunded")),
                "Actor Advance Balance Held     : INR " + fmtObj(summary.get("balanceHeldByCastingCompany"))
        );
        List<String> entryLines = new ArrayList<>();
        for (LedgerEntry e : entries) {
            entryLines.add(nvlDate(e.getCreatedAt()) + " | " + nvl(e.getEntryCode()) + " | " + nvl(e.getEntryType())
                    + " | " + nvl(e.getDirection()) + " | Gross INR " + fmt(e.getGrossAmount())
                    + " | TDS INR " + fmt(e.getTdsAmount()) + " | Net INR " + fmt(e.getNetAmount())
                    + " | " + nvl(e.getPartyName()) + " (" + nvl(e.getReason()) + ")");
        }
        if (entryLines.isEmpty()) entryLines.add("No ledger entries recorded yet.");
        return pdfExportService.buildReportPdf(
                "FACE REQUEST ESCROW LEDGER - " + (fr != null ? nvl(fr.getRequestCode()) : ""),
                fr != null ? nvl(fr.getProjectName()) : "Entertainment World Ledger",
                List.of(
                        new SimplePdfExportService.PdfSection("Summary Balances", sumLines),
                        new SimplePdfExportService.PdfSection("Immutable Ledger Entries", entryLines)
                )
        );
    }

    public byte[] buildTransactionHistoryPdf(
            String companyName,
            Map<String, Object> summary,
            List<Map<String, Object>> rows
    ) {
        List<String> sumLines = List.of(
                "Production House   : " + nvl(companyName),
                "Total Paid         : INR " + fmtObj(summary.get("totalPaid")),
                "Total Refunded     : INR " + fmtObj(summary.get("totalRefunded")),
                "Total Pending      : INR " + fmtObj(summary.get("pendingAmount")),
                "Transactions Count : " + String.valueOf(summary.getOrDefault("transactionCount", rows.size()))
        );
        List<String> rowLines = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            rowLines.add(String.valueOf(r.getOrDefault("dateTime", "")) + " | "
                    + String.valueOf(r.getOrDefault("transactionType", "PAYMENT")) + " | "
                    + String.valueOf(r.getOrDefault("requestCode", "")) + " " + String.valueOf(r.getOrDefault("projectName", "")) + " | "
                    + String.valueOf(r.getOrDefault("castingCompanyName", "")) + " | "
                    + String.valueOf(r.getOrDefault("paymentMethod", "")) + " | INR "
                    + fmtObj(r.get("amount")) + " | " + String.valueOf(r.getOrDefault("status", "")) + " | Inv: "
                    + String.valueOf(r.getOrDefault("invoiceNumber", "-")));
        }
        if (rowLines.isEmpty()) rowLines.add("No matching transactions.");
        return pdfExportService.buildReportPdf(
                "PRODUCTION HOUSE TRANSACTION HISTORY",
                nvl(companyName) + " - Filtered Export",
                List.of(
                        new SimplePdfExportService.PdfSection("Summary", sumLines),
                        new SimplePdfExportService.PdfSection("Transactions", rowLines)
                )
        );
    }

    public byte[] buildMonthlyTaxSummaryPdf(int year, int month, Map<String, Object> report) {
        List<String> lines = List.of(
                "Period                    : " + year + "-" + String.format("%02d", month),
                "Invoices Issued Count     : " + report.get("invoiceCount"),
                "Total Gross Collections   : INR " + fmtObj(report.get("totalInvoicedInr")),
                "Actor Advances Pass-Thru  : INR " + fmtObj(report.get("totalAdvancesPassThroughInr")),
                "Total Service Fee Earned  : INR " + fmtObj(report.get("totalServiceFeeInr")),
                "Total CGST Collected      : INR " + fmtObj(report.get("totalCgstInr")),
                "Total SGST Collected      : INR " + fmtObj(report.get("totalSgstInr")),
                "Total IGST Collected      : INR " + fmtObj(report.get("totalIgstInr")),
                "Total GST Collected       : INR " + fmtObj(report.get("totalGstInr")),
                "Actor Payments Made Count : " + report.get("actorPaymentsCount"),
                "Total Gross Actor Advances: INR " + fmtObj(report.get("totalActorGrossInr")),
                "Total TDS Deducted        : INR " + fmtObj(report.get("totalTdsDeductedInr")),
                "Total Net Paid to Actors  : INR " + fmtObj(report.get("totalActorNetPaidInr")),
                "Credit Notes / Refunds    : INR " + fmtObj(report.get("totalRefundedInr"))
        );
        return pdfExportService.buildReportPdf(
                "MONTHLY GST & TDS ACCOUNTANT SUMMARY (" + year + "-" + String.format("%02d", month) + ")",
                "Tax settings must be confirmed with your accountant before going live.",
                List.of(new SimplePdfExportService.PdfSection("Monthly Totals", lines))
        );
    }

    public byte[] buildOfferLetterPdf(OfferLetter offer, FaceRequest fr) {
        List<SimplePdfExportService.PdfSection> sections = new ArrayList<>();
        sections.add(new SimplePdfExportService.PdfSection("Legal Disclaimer", List.of(
                "Sample terms. Please have these reviewed by a lawyer before use.",
                "Offer Number: " + nvl(offer.getOfferNumber()) + " | Version: v" + offer.getVersion() + " | Status: " + nvl(offer.getStatus())
        )));
        sections.add(new SimplePdfExportService.PdfSection("1. Parties & Role Details", List.of(
                "Project          : " + nvl(offer.getProjectName()) + (fr != null ? " (" + nvl(fr.getRequestCode()) + ")" : ""),
                "Production House : " + (fr != null && fr.getProductionHouse() != null ? nvl(fr.getProductionHouse().getCompanyName()) : "-"),
                "Actor / Artist   : " + nvl(offer.getActorName()),
                "Character / Role : " + nvl(offer.getRoleName()),
                "Offer Valid Until: " + (offer.getValidUntil() != null ? offer.getValidUntil().toString() : "-")
        )));
        sections.add(new SimplePdfExportService.PdfSection("2. Compensation & Payment Terms (Direct PC to Actor)", List.of(
                "Offer Type       : " + nvl(offer.getOfferType()),
                "Fee Amount       : " + nvl(offer.getCurrency()) + " " + fmt(offer.getFeeAmount()) + " x " + offer.getUnitCount(),
                "Total Fee        : " + nvl(offer.getCurrency()) + " " + fmt(offer.getTotalFeeAmount()),
                "Advance          : " + nvl(offer.getCurrency()) + " " + fmt(offer.getAdvanceAmount()) + " (" + fmt(offer.getAdvancePercent()) + "%)",
                "Balance Due Date : " + (offer.getBalanceDueDate() != null ? offer.getBalanceDueDate().toString() : "-"),
                "TDS Applicable   : " + (offer.isTdsApplicable() ? "YES (" + fmt(offer.getTdsRatePercent()) + "%)" : "NO"),
                "Zero Fee Policy  : No platform or casting fee is charged to the actor."
        )));
        sections.add(new SimplePdfExportService.PdfSection("3. Shoot Schedule & Logistics", List.of(
                "Shoot Dates      : " + (offer.getShootStartDate() != null ? offer.getShootStartDate() : "-") + " to " + (offer.getShootEndDate() != null ? offer.getShootEndDate() : "-"),
                "Location         : " + nonEmpty(offer.getShootLocation(), "-"),
                "Call Time        : " + nonEmpty(offer.getCallTime(), "-"),
                "Working Hours    : " + nonEmpty(offer.getWorkingHours(), "-"),
                "OT/Travel/Food   : " + nonEmpty(offer.getOvertimeTravelStayFoodTerms(), "As mutually agreed")
        )));
        sections.add(new SimplePdfExportService.PdfSection("4. Rights, Cancellation & Confidentiality", List.of(
                "Cancellation/Kill Fee : " + nonEmpty(offer.getCancellationKillFeeTerms(), "Standard kill-fee policy applies."),
                "Usage / Rights        : " + nonEmpty(offer.getUsageRightsTerms(), "As agreed for project distribution."),
                "Credit Terms          : " + nonEmpty(offer.getCreditTerms(), "Standard on-screen credit."),
                "Confidentiality       : " + nonEmpty(offer.getConfidentialityTerms(), "Project script and details remain confidential."),
                "Notes                 : " + nonEmpty(offer.getNotes(), "-")
        )));
        return pdfExportService.buildReportPdf(
                "ACTOR OFFER LETTER - " + nvl(offer.getOfferNumber()) + " (v" + offer.getVersion() + ")",
                "Direct Production House Offer | Entertainment World",
                sections
        );
    }

    public byte[] buildInvoicesZip(List<Invoice> invoices, Map<Long, FaceRequest> faceRequestsById) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos)) {
            for (Invoice inv : invoices) {
                FaceRequest fr = faceRequestsById.get(inv.getFaceRequestId());
                byte[] pdfBytes = buildInvoicePdf(inv, fr);
                String safeName = inv.getInvoiceNumber().replaceAll("[^a-zA-Z0-9._-]", "_") + ".pdf";
                ZipEntry entry = new ZipEntry(safeName);
                zos.putNextEntry(entry);
                zos.write(pdfBytes);
                zos.closeEntry();
            }
            zos.finish();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to assemble invoices ZIP archive.", ex);
        }
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static String nonEmpty(String s, String fallback) { return (s == null || s.isBlank()) ? fallback : s; }
    private static String fmt(BigDecimal bd) { return (bd == null ? BigDecimal.ZERO : bd).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(); }
    private static String fmtObj(Object v) {
        if (v instanceof BigDecimal bd) return fmt(bd);
        return v == null ? "0.00" : String.valueOf(v);
    }
    private static String nvlDate(java.time.LocalDateTime dt) {
        return dt == null ? "-" : dt.toString().replace('T', ' ').substring(0, Math.min(19, dt.toString().length()));
    }
}
