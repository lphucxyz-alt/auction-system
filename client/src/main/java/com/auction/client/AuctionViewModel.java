package com.auction.client;

import com.auction.common.model.AuctionStatus;

public class AuctionViewModel {
        private String itemName;
        private double currentHighestPrice;
        private AuctionStatus status;

        public AuctionViewModel(String itemName, double currentHighestPrice, AuctionStatus status) {
            this.itemName = itemName;
            this.currentHighestPrice = currentHighestPrice;
            this.status = status;
        }
        public String getItemName(){
            return itemName;
        }
        public double getCurrentHighestPrice(){
            return currentHighestPrice;
        }
        public AuctionStatus getStatus(){
            return status;
        }
    }
