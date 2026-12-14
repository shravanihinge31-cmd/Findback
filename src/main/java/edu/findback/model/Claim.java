package edu.findback.model;

/** A student's request to receive a found item. */
public class Claim {
    private int id;
    private int itemId;
    private int claimantId;
    private String proof;              // identifying details given by the student
    private String status;             // PENDING, APPROVED or REJECTED
    private String createdAt;
    private String itemName;           // these three come from a JOIN and are only used for display
    private String itemDescription;
    private String claimantName;

    public Claim(int id, int itemId, int claimantId, String proof, String status, String createdAt,
                 String itemName, String itemDescription, String claimantName) {
        this.id = id; this.itemId = itemId; this.claimantId = claimantId; this.proof = proof;
        this.status = status; this.createdAt = createdAt; this.itemName = itemName;
        this.itemDescription = itemDescription; this.claimantName = claimantName;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getItemId() { return itemId; }
    public void setItemId(int itemId) { this.itemId = itemId; }
    public int getClaimantId() { return claimantId; }
    public void setClaimantId(int claimantId) { this.claimantId = claimantId; }
    public String getProof() { return proof; }
    public void setProof(String proof) { this.proof = proof; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemDescription() { return itemDescription; }
    public void setItemDescription(String itemDescription) { this.itemDescription = itemDescription; }
    public String getClaimantName() { return claimantName; }
    public void setClaimantName(String claimantName) { this.claimantName = claimantName; }
}
