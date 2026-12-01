package com.aeroguard.view;

import com.aeroguard.model.Recommendation;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Health & Environmental Recommendations screen:
 * 1) Live context-driven active network advisories (showing Trigger Reason + Pollutant Guidance)
 * 2) Persistent 6-tier CPCB advisory matrix table with Admin customization editor.
 */
public class RecommendationView {

    private final ScrollPane scrollRoot;
    private final VBox activeAdvisoriesBox;
    private final TableView<Recommendation> matrixTable;

    // Admin Editor Form
    private final Label editCategoryLabel;
    private final TextField headlineField;
    private final TextArea outdoorArea;
    private final TextArea maskArea;
    private final TextArea ventilationArea;
    private final TextArea sensitiveArea;
    private final TextArea environmentalArea;
    private final Button saveTemplateButton;
    private final Label feedbackLabel;

    public RecommendationView() {
        VBox content = new VBox(14);
        content.setPadding(new Insets(2, 4, 14, 2));

        // Active Advisories Card
        VBox activeCard = new VBox(10);
        activeCard.getStyleClass().add("card");
        Label activeHeading = new Label("Live Network Health, Environmental & Maintenance Advisories");
        activeHeading.getStyleClass().add("section-title");
        Label activeSub = new Label("Dynamically generated from latest station AQI readings, dominant pollutants, alert thresholds, and sensor health.");
        activeSub.getStyleClass().add("muted-label");
        activeAdvisoriesBox = new VBox(10);
        activeCard.getChildren().addAll(activeHeading, activeSub, activeAdvisoriesBox);

        // Persistent 6-Tier CPCB Matrix + Editor
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.58);
        split.setPrefHeight(430);

        VBox tableCard = new VBox(8);
        tableCard.getStyleClass().add("card");
        Label tblTitle = new Label("Persistent CPCB 6-Tier Advisory Matrix (`recommendations` table)");
        tblTitle.getStyleClass().add("section-title");
        matrixTable = buildTable();
        VBox.setVgrow(matrixTable, Priority.ALWAYS);
        tableCard.getChildren().addAll(tblTitle, matrixTable);

        VBox editorCard = new VBox(8);
        editorCard.getStyleClass().add("card");
        Label edTitle = new Label("Edit Selected CPCB Advisory Template (Admin Only)");
        edTitle.getStyleClass().add("section-title");

        editCategoryLabel = new Label("Select a row from the CPCB matrix to inspect or edit.");
        editCategoryLabel.getStyleClass().add("muted-label");

        headlineField = new TextField();
        outdoorArea = createArea(2);
        maskArea = createArea(2);
        ventilationArea = createArea(2);
        sensitiveArea = createArea(2);
        environmentalArea = createArea(2);

        saveTemplateButton = new Button("Save Advisory Template to Database");
        saveTemplateButton.getStyleClass().add("btn-primary");
        saveTemplateButton.setDisable(true);

        feedbackLabel = new Label();
        feedbackLabel.setWrapText(true);

        editorCard.getChildren().addAll(
                edTitle, editCategoryLabel,
                new Label("Headline"), headlineField,
                new Label("Outdoor Activity Guidance"), outdoorArea,
                new Label("Mask Guidance"), maskArea,
                new Label("Ventilation Advice"), ventilationArea,
                new Label("Sensitive Groups Advice"), sensitiveArea,
                new Label("Environmental / Mitigation Action"), environmentalArea,
                new Separator(),
                new HBox(10, saveTemplateButton),
                feedbackLabel);

        split.getItems().addAll(tableCard, editorCard);
        content.getChildren().addAll(activeCard, split);

        scrollRoot = new ScrollPane(content);
        scrollRoot.setFitToWidth(true);
        scrollRoot.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
    }

    private TextArea createArea(int rows) {
        TextArea ta = new TextArea();
        ta.setWrapText(true);
        ta.setPrefRowCount(rows);
        return ta;
    }

    @SuppressWarnings("unchecked")
    private TableView<Recommendation> buildTable() {
        TableView<Recommendation> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Recommendation, String> catCol = new TableColumn<>("CPCB Category");
        catCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAqiCategory().getLabel()));

        TableColumn<Recommendation, String> rangeCol = new TableColumn<>("AQI Range");
        rangeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getMinAqi() + " - " + c.getValue().getMaxAqi()));

        TableColumn<Recommendation, String> headCol = new TableColumn<>("Headline");
        headCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getHeadline()));

        TableColumn<Recommendation, String> maskCol = new TableColumn<>("Mask Guidance");
        maskCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaskGuidance()));

        table.getColumns().addAll(catCol, rangeCol, headCol, maskCol);
        return table;
    }

    public VBox buildAdvisoryCardNode(Recommendation rec) {
        VBox box = new VBox(5);
        box.setPadding(new Insets(12));
        box.setStyle("-fx-background-color: #F8FAFC; -fx-border-color: "
                + rec.getAqiCategory().getHexColor()
                + " #E2E8F0 #E2E8F0 #E2E8F0; -fx-border-width: 0 0 0 4; -fx-background-radius: 8; -fx-border-radius: 8;");

        Label headline = new Label("[" + rec.getAqiCategory().getLabel() + "] " + rec.getHeadline());
        headline.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0F172A;");
        headline.setWrapText(true);

        Label reason = new Label("Trigger Reason: " + (rec.getTriggerReason() != null ? rec.getTriggerReason() : "Live network status"));
        reason.setStyle("-fx-font-weight: 600; -fx-text-fill: #0F766E;");
        reason.setWrapText(true);

        Label pol = new Label("Pollutant Focus: " + (rec.getPollutantGuidance() != null ? rec.getPollutantGuidance() : ""));
        pol.setWrapText(true);

        Label outdoor = new Label("• Outdoor: " + rec.getOutdoorActivity());
        outdoor.setWrapText(true);
        Label mask = new Label("• Mask: " + rec.getMaskGuidance());
        mask.setWrapText(true);
        Label vent = new Label("• Ventilation: " + rec.getVentilationAdvice());
        vent.setWrapText(true);
        Label sens = new Label("• Sensitive Groups: " + rec.getSensitiveGroupsAdvice());
        sens.setWrapText(true);
        Label env = new Label("• Action: " + rec.getEnvironmentalAction());
        env.setWrapText(true);

        box.getChildren().addAll(headline, reason, pol, outdoor, mask, vent, sens, env);
        return box;
    }

    public ScrollPane getRoot() { return scrollRoot; }
    public VBox getActiveAdvisoriesBox() { return activeAdvisoriesBox; }
    public TableView<Recommendation> getMatrixTable() { return matrixTable; }
    public Label getEditCategoryLabel() { return editCategoryLabel; }
    public TextField getHeadlineField() { return headlineField; }
    public TextArea getOutdoorArea() { return outdoorArea; }
    public TextArea getMaskArea() { return maskArea; }
    public TextArea getVentilationArea() { return ventilationArea; }
    public TextArea getSensitiveArea() { return sensitiveArea; }
    public TextArea getEnvironmentalArea() { return environmentalArea; }
    public Button getSaveTemplateButton() { return saveTemplateButton; }
    public Label getFeedbackLabel() { return feedbackLabel; }
}
