package com.auction.client;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Centralized JavaFX modal alert and confirmation dialog helper. */
public final class UiAlerts {
  private UiAlerts() {}

  /** Displays a modal information, warning, or error dialog. */
  public static void show(Alert.AlertType type, String title, String message) {
    Alert alert = new Alert(type);
    alert.setTitle(title);
    alert.setHeaderText(null);
    alert.setContentText(message);
    alert.showAndWait();
  }

  /** Displays an OK/Cancel confirmation modal and returns true only when OK is chosen. */
  public static boolean confirm(Window owner, String message) {
    Alert alert =
        new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
    if (owner != null) {
      alert.initOwner(owner);
    }
    return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
  }
}

