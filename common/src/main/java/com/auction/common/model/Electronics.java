
package com.auction.common.model;

public class Electronics extends Item {
    private static final long serialVersionUID = 1L;
    private int warrantyMonths;

    public Electronics(
            String name,
            String description,
            long startingPrice,
            int warrantyMonths) {

        super(name, description, startingPrice);

        if (warrantyMonths < 0) {
            throw new IllegalArgumentException(
                    "Warranty months cannot be negative");
        }

        this.warrantyMonths = warrantyMonths;
    }

    public int getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(int warrantyMonths) {
        if (warrantyMonths < 0) {
            throw new IllegalArgumentException(
                    "Warranty months cannot be negative");
        }

        this.warrantyMonths = warrantyMonths;
    }

    @Override
    public void printInfo() {
        System.out.println("Type: Electronics");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Starting price: " + getStartingPrice());
        System.out.println("Warranty: " + warrantyMonths + " months");
    }
}
