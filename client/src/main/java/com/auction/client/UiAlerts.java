package com.auction.client;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Utility helpers for modal JavaFX alert and confirmation dialogs. */
public final class UiAlerts {
  private UiAlerts() {}

  /** Displays a modal alert dialog with the specified type, title, and message body. */
  public static void show(Alert.AlertType type, String title, String message) {
    Alert alert = new Alert(type);
    alert.setTitle(title);
    alert.setHeaderText(null);
    alert.setContentText(message);
    alert.showAndWait();
  }

  /** Shows a confirmation dialog owned by {@code owner} and returns whether OK was selected. */
  public static boolean confirm(Window owner, String message) {
    Alert alert =
        new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
    if (owner != null) {
      alert.initOwner(owner);
    }
    return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
  }
}
