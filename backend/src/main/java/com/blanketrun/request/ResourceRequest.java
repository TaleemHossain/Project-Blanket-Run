package com.blanketrun.request;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondaryPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSecondarySortKey;

import java.util.List;

@DynamoDbBean
public class ResourceRequest {

    private String requestId;
    private String organizerId;
    private String org;
    private String initials;
    private String color;
    private String title;
    private String note;
    private Integer original;
    private Integer amount;
    private String address;
    private Double latitude;
    private Double longitude;
    private String geohash4;
    private String phone;
    private String contactEmail;
    private List<String> imageUrls;
    private String privateCodeHash;
    private String status; // PENDING | IN_PROGRESS | COMPLETED | CANCELLED
    private String createdAt;
    private String updatedAt;

    public ResourceRequest() {
    }

    @DynamoDbPartitionKey
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_ORGANIZER")
    public String getOrganizerId() { return organizerId; }
    public void setOrganizerId(String organizerId) { this.organizerId = organizerId; }

    public String getOrg() { return org; }
    public void setOrg(String org) { this.org = org; }

    public String getInitials() { return initials; }
    public void setInitials(String initials) { this.initials = initials; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Integer getOriginal() { return original; }
    public void setOriginal(Integer original) { this.original = original; }

    public Integer getAmount() { return amount; }
    public void setAmount(Integer amount) { this.amount = amount; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_GEOHASH")
    public String getGeohash4() { return geohash4; }
    public void setGeohash4(String geohash4) { this.geohash4 = geohash4; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    public List<String> getImageUrls() { return imageUrls; }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }

    public String getPrivateCodeHash() { return privateCodeHash; }
    public void setPrivateCodeHash(String privateCodeHash) { this.privateCodeHash = privateCodeHash; }

    @DynamoDbSecondaryPartitionKey(indexNames = "GSI_STATUS")
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @DynamoDbSecondarySortKey(indexNames = {"GSI_ORGANIZER", "GSI_STATUS", "GSI_GEOHASH"})
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
