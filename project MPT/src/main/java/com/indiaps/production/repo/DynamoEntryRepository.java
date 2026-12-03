package com.indiaps.production.repo;

import com.indiaps.production.model.ProductionEntry;
import com.indiaps.production.service.EntryService;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DynamoEntryRepository implements EntryService.EntryStore {

    private static final String TABLE_NAME = "Entries";
    private static final String GSI_NAME = "entryId-index";
    private static final String LOCAL_ENDPOINT = "http://localhost:8000";

    private final DynamoDbClient dynamoDb;

    public DynamoEntryRepository() {
        this(defaultLocalClient());
    }

    public DynamoEntryRepository(DynamoDbClient dynamoDb) {
        this.dynamoDb = dynamoDb;
    }

    public static DynamoDbClient defaultLocalClient() {
        return DynamoDbClient.builder()
                .endpointOverride(URI.create(LOCAL_ENDPOINT))
                .region(Region.US_EAST_1)
                .credentialsProvider(
                        StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"))
                )
                .build();
    }

    private AttributeValue avString(String val) {
        return AttributeValue.builder().s(val).build();
    }

    private AttributeValue avNumber(int val) {
        return AttributeValue.builder().n(Integer.toString(val)).build();
    }

    private String buildPk(String machineId, String shiftDate) {
        return machineId + "#" + shiftDate;
    }

    private String formatSkHour(int hour) {
        return String.format("%02d", hour);
    }

    private Map<String, AttributeValue> toItem(ProductionEntry entry) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("PK", avString(buildPk(entry.getMachineId(), entry.getShiftDate())));
        item.put("SK", avString(formatSkHour(entry.getHour())));
        item.put("entryId", avString(entry.getEntryId()));
        item.put("machineId", avString(entry.getMachineId()));
        item.put("shiftDate", avString(entry.getShiftDate()));
        item.put("hour", avNumber(entry.getHour()));
        item.put("producedQty", avNumber(entry.getProducedQty()));
        item.put("rejectedQty", avNumber(entry.getRejectedQty()));
        return item;
    }

    private ProductionEntry fromItem(Map<String, AttributeValue> item) {
        ProductionEntry entry = new ProductionEntry();
        if (item.containsKey("entryId")) entry.setEntryId(item.get("entryId").s());
        if (item.containsKey("machineId")) entry.setMachineId(item.get("machineId").s());
        if (item.containsKey("shiftDate")) entry.setShiftDate(item.get("shiftDate").s());
        if (item.containsKey("hour")) entry.setHour(Integer.parseInt(item.get("hour").n()));
        if (item.containsKey("producedQty")) entry.setProducedQty(Integer.parseInt(item.get("producedQty").n()));
        if (item.containsKey("rejectedQty")) entry.setRejectedQty(Integer.parseInt(item.get("rejectedQty").n()));
        return entry;
    }

    private Map<String, AttributeValue> findKeyByEntryId(String entryId) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName(GSI_NAME)
                .keyConditionExpression("entryId = :eid")
                .expressionAttributeValues(Map.of(":eid", avString(entryId)))
                .limit(1)
                .build();

        QueryResponse response = dynamoDb.query(queryRequest);
        if (response.items().isEmpty()) {
            return null;
        }
        Map<String, AttributeValue> found = response.items().get(0);
        return Map.of(
                "PK", found.get("PK"),
                "SK", found.get("SK")
        );
    }

    @Override
    public ProductionEntry createEntry(ProductionEntry entry) {
        PutItemRequest request = PutItemRequest.builder()
                .tableName(TABLE_NAME)
                .item(toItem(entry))
                .conditionExpression("attribute_not_exists(PK) AND attribute_not_exists(SK)")
                .build();

        try {
            dynamoDb.putItem(request);
            return entry;
        } catch (ConditionalCheckFailedException ex) {
            throw new EntryService.DuplicateEntryException(
                    "An entry already exists for machine " + entry.getMachineId()
                            + " on " + entry.getShiftDate() + " at hour " + entry.getHour()
            );
        }
    }

    @Override
    public List<ProductionEntry> listEntries(String machineId, String shiftDate) {
        QueryRequest request = QueryRequest.builder()
                .tableName(TABLE_NAME)
                .keyConditionExpression("PK = :pk")
                .expressionAttributeValues(Map.of(":pk", avString(buildPk(machineId, shiftDate))))
                .build();

        QueryResponse response = dynamoDb.query(request);
        return response.items().stream()
                .map(this::fromItem)
                .collect(Collectors.toList());
    }

    @Override
    public ProductionEntry updateEntry(String entryId, ProductionEntry updatedFields) {
        Map<String, AttributeValue> key = findKeyByEntryId(entryId);
        if (key == null) {
            throw new EntryService.NotFoundException("Entry not found with id: " + entryId);
        }

        Map<String, AttributeValue> existing = dynamoDb.getItem(GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(key)
                .build()).item();
        if (existing == null || existing.isEmpty()) {
            throw new EntryService.NotFoundException("Entry not found with id: " + entryId);
        }

        String newPk = buildPk(updatedFields.getMachineId(), updatedFields.getShiftDate());
        String newSk = formatSkHour(updatedFields.getHour());
        String oldPk = key.get("PK").s();
        String oldSk = key.get("SK").s();

        if (!oldPk.equals(newPk) || !oldSk.equals(newSk)) {
            ProductionEntry replacement = new ProductionEntry(
                    entryId,
                    updatedFields.getMachineId(),
                    updatedFields.getShiftDate(),
                    updatedFields.getHour(),
                    updatedFields.getProducedQty(),
                    updatedFields.getRejectedQty()
            );
            createEntry(replacement);
            dynamoDb.deleteItem(DeleteItemRequest.builder()
                    .tableName(TABLE_NAME)
                    .key(key)
                    .build());
            return replacement;
        }

        Map<String, String> attrNames = Map.of(
                "#m", "machineId",
                "#d", "shiftDate",
                "#h", "hour",
                "#p", "producedQty",
                "#r", "rejectedQty"
        );
        Map<String, AttributeValue> attrValues = Map.of(
                ":m", avString(updatedFields.getMachineId()),
                ":d", avString(updatedFields.getShiftDate()),
                ":h", avNumber(updatedFields.getHour()),
                ":p", avNumber(updatedFields.getProducedQty()),
                ":r", avNumber(updatedFields.getRejectedQty())
        );

        UpdateItemRequest updateRequest = UpdateItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(key)
                .updateExpression("SET #m = :m, #d = :d, #h = :h, #p = :p, #r = :r")
                .expressionAttributeNames(attrNames)
                .expressionAttributeValues(attrValues)
                .returnValues("ALL_NEW")
                .build();

        Map<String, AttributeValue> updatedItem = dynamoDb.updateItem(updateRequest).attributes();
        return fromItem(updatedItem);
    }

    @Override
    public boolean deleteEntry(String entryId) {
        Map<String, AttributeValue> key = findKeyByEntryId(entryId);
        if (key == null) {
            return false;
        }
        dynamoDb.deleteItem(DeleteItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(key)
                .build());
        return true;
    }
}