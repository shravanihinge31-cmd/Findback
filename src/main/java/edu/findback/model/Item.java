package edu.findback.model;

/** One lost report or one found report. */
public class Item {
    private int id;
    private String type;          // LOST or FOUND
    private String name;
    private String category;
    private String colour;
    private String location;      // last seen (lost) or found location (found)
    private String itemDate;      // yyyy-MM-dd
    private String description;
    private String status;        // OPEN or RETURNED
    private int reportedBy;       // id of the student who reported it

    public Item(int id, String type, String name, String category, String colour, String location,
                String itemDate, String description, String status, int reportedBy) {
        this.id = id; this.type = type; this.name = name; this.category = category; this.colour = colour;
        this.location = location; this.itemDate = itemDate; this.description = description;
        this.status = status; this.reportedBy = reportedBy;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getColour() { return colour; }
    public void setColour(String colour) { this.colour = colour; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getItemDate() { return itemDate; }
    public void setItemDate(String itemDate) { this.itemDate = itemDate; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getReportedBy() { return reportedBy; }
    public void setReportedBy(int reportedBy) { this.reportedBy = reportedBy; }
}
