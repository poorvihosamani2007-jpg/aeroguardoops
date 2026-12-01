package com.aeroguard.controller;

import com.aeroguard.model.Recommendation;
import com.aeroguard.service.AppContext;
import com.aeroguard.view.DialogHelper;
import com.aeroguard.view.RecommendationView;
import javafx.collections.FXCollections;
import javafx.scene.Node;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Controller for live Health & Environmental Recommendations and Admin CPCB template customization.
 */
public class RecommendationController implements ScreenController {

    private final AppContext context;
    private final RecommendationView view;
    private final BiConsumer<Boolean, String> statusCallback;
    private Recommendation selectedTemplate;

    public RecommendationController(AppContext context, BiConsumer<Boolean, String> statusCallback) {
        this.context = context;
        this.view = new RecommendationView();
        this.statusCallback = statusCallback;

        bindEvents();
    }

    private void bindEvents() {
        view.getMatrixTable().getSelectionModel().selectedItemProperty().addListener((obs, oldV, sel) -> {
            selectedTemplate = sel;
            populateEditor(sel);
        });
        view.getSaveTemplateButton().setOnAction(e -> saveTemplate());
    }

    @Override
    public Node getViewNode() {
        return view.getRoot();
    }

    @Override
    public void refresh() {
        statusCallback.accept(true, "Generating live network advisories from database...");
        context.getTaskRunner().runAsync(
                () -> {
                    List<Recommendation> active = context.getRecommendationService().generateActiveNetworkRecommendations();
                    List<Recommendation> matrix = context.getRecommendationService().getAllAdvisoryMatrix();
                    return new Object[]{active, matrix};
                },
                arr -> {
                    @SuppressWarnings("unchecked")
                    List<Recommendation> active = (List<Recommendation>) arr[0];
                    @SuppressWarnings("unchecked")
                    List<Recommendation> matrix = (List<Recommendation>) arr[1];

                    view.getActiveAdvisoriesBox().getChildren().clear();
                    for (Recommendation rec : active) {
                        view.getActiveAdvisoriesBox().getChildren().add(view.buildAdvisoryCardNode(rec));
                    }
                    view.getMatrixTable().setItems(FXCollections.observableArrayList(matrix));
                    statusCallback.accept(false, "Loaded " + active.size() + " active advisory card(s) and "
                            + matrix.size() + " CPCB template(s).");
                },
                err -> {
                    statusCallback.accept(false, "Failed to load recommendations.");
                    DialogHelper.showError("Recommendations Error", err.getMessage());
                }
        );
    }

    private void populateEditor(Recommendation rec) {
        boolean isAdmin = context.getAuthService().getCurrentUser() != null
                && context.getAuthService().getCurrentUser().canManageSettings();

        if (rec == null) {
            view.getEditCategoryLabel().setText("Select a row from the CPCB matrix to inspect or edit.");
            view.getHeadlineField().clear();
            view.getOutdoorArea().clear();
            view.getMaskArea().clear();
            view.getVentilationArea().clear();
            view.getSensitiveArea().clear();
            view.getEnvironmentalArea().clear();
            view.getSaveTemplateButton().setDisable(true);
            return;
        }

        view.getEditCategoryLabel().setText("Editing CPCB Category: " + rec.getAqiCategory().getLabel()
                + " (AQI " + rec.getMinAqi() + " - " + rec.getMaxAqi() + ")"
                + (isAdmin ? "" : " — Read-Only (Admin required to save)"));
        view.getHeadlineField().setText(rec.getHeadline());
        view.getOutdoorArea().setText(rec.getOutdoorActivity());
        view.getMaskArea().setText(rec.getMaskGuidance());
        view.getVentilationArea().setText(rec.getVentilationAdvice());
        view.getSensitiveArea().setText(rec.getSensitiveGroupsAdvice());
        view.getEnvironmentalArea().setText(rec.getEnvironmentalAction());
        view.getSaveTemplateButton().setDisable(!isAdmin);
        view.getFeedbackLabel().setText("");
    }

    private void saveTemplate() {
        if (selectedTemplate == null) return;
        selectedTemplate.setHeadline(view.getHeadlineField().getText().trim());
        selectedTemplate.setOutdoorActivity(view.getOutdoorArea().getText().trim());
        selectedTemplate.setMaskGuidance(view.getMaskArea().getText().trim());
        selectedTemplate.setVentilationAdvice(view.getVentilationArea().getText().trim());
        selectedTemplate.setSensitiveGroupsAdvice(view.getSensitiveArea().getText().trim());
        selectedTemplate.setEnvironmentalAction(view.getEnvironmentalArea().getText().trim());

        statusCallback.accept(true, "Saving CPCB advisory template...");
        context.getTaskRunner().runAsync(
                () -> context.getRecommendationService().updateRecommendationTemplate(selectedTemplate),
                ok -> {
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #059669;");
                    view.getFeedbackLabel().setText("Saved " + selectedTemplate.getAqiCategory().getLabel()
                            + " template to database.");
                    refresh();
                },
                err -> {
                    statusCallback.accept(false, "Template save failed.");
                    view.getFeedbackLabel().setStyle("-fx-text-fill: #DC2626;");
                    view.getFeedbackLabel().setText(err.getMessage());
                }
        );
    }
}
