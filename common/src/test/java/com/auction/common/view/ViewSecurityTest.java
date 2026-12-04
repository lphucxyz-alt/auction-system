package com.auction.common.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.model.Admin;
import com.auction.common.model.Art;
import com.auction.common.model.Bidder;
import com.auction.common.model.Electronics;
import com.auction.common.model.Item;
import com.auction.common.model.Role;
import com.auction.common.model.Seller;
import com.auction.common.model.User;
import com.auction.common.model.Vehicle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

/** Week 10 encapsulation and public view tests for Role A domain models. */
class ViewSecurityTest {

  @Test
  void userViewExcludesPasswordHashAndPreservesIdentity() throws Exception {
    User bidder = new Bidder("alice", "alice@example.com", "secret-salt:secret-hash");
    UserView view = UserView.from(bidder);

    assertEquals(bidder.getId(), view.getId());
    assertEquals("alice", view.getUsername());
    assertEquals(Role.BIDDER, view.getRole());
    assertFalse(bidder.toString().contains("secret-hash"));

    for (Field field : UserView.class.getDeclaredFields()) {
      assertFalse(field.getName().toLowerCase().contains("password"));
    }

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
      out.writeObject(view);
    }
    ByteArrayInputStream input = new ByteArrayInputStream(bytes.toByteArray());
    try (ObjectInputStream in = new ObjectInputStream(input)) {
      UserView restored = (UserView) in.readObject();
      assertEquals(view.getId(), restored.getId());
      assertEquals("alice", restored.getUsername());
      assertEquals(Role.BIDDER, restored.getRole());
    }

    assertEquals(Role.SELLER, UserView.from(new Seller("bob", "hash")).getRole());
    assertEquals(Role.ADMIN, UserView.from(new Admin("root", "hash")).getRole());
    assertThrows(IllegalArgumentException.class, () -> UserView.from(null));
  }

  @Test
  void itemViewAndPolymorphicFormatInfoWorkForAllSubtypes() {
    Item electronics = new Electronics("iPhone 16", "New", 20_000_000L, 12);
    ItemView elecView = ItemView.from(electronics);
    assertEquals("ELECTRONICS", electronics.getCategory());
    assertEquals(12, elecView.getWarrantyMonths());
    assertNull(elecView.getArtist());
    assertNull(elecView.getMileage());
    assertTrue(electronics.formatInfo().contains("12 tháng"));

    Item art = new Art("Hoa sen", "Sơn dầu", 5_000_000L, "Bùi Xuân Phái");
    ItemView artView = ItemView.from(art);
    assertEquals("ART", art.getCategory());
    assertEquals("Bùi Xuân Phái", artView.getArtist());
    assertNull(artView.getWarrantyMonths());
    assertTrue(art.formatInfo().contains("Bùi Xuân Phái"));

    Item vehicle = new Vehicle("Honda SH", "Chính chủ", 70_000_000L, 3500L);
    ItemView vehicleView = ItemView.from(vehicle);
    assertEquals("VEHICLE", vehicle.getCategory());
    assertEquals(3500L, vehicleView.getMileage());
    assertNull(vehicleView.getArtist());
    assertTrue(vehicle.formatInfo().contains("3500 km"));

    assertThrows(IllegalArgumentException.class, () -> ItemView.from(null));
  }
}
