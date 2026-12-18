package com.bayandin.medicamentstateregister;

public class SearchResultItem {

    private final int idMedicinalProduct;
    private final String title;
    private final String subtitle;
    private final String price;
    private final String packaging;
    private final String barcode;

    public SearchResultItem(int idMedicinalProduct,
                            String title,
                            String subtitle,
                            String price,
                            String packaging,
                            String barcode) {
        this.idMedicinalProduct = idMedicinalProduct;
        this.title = title;
        this.subtitle = subtitle;
        this.price = price;
        this.packaging = packaging;
        this.barcode = barcode;
    }

    public int getIdMedicinalProduct() {
        return idMedicinalProduct;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public String getPrice() {
        return price;
    }

    public String getPackaging() {
        return packaging;
    }

    public String getBarcode() {
        return barcode;
    }
}
