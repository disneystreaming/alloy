$version: "2.0"

namespace jsonname

use alloy#simpleRestJson

@simpleRestJson
service ThingService {
    version: "1"
    operations: [GetThing, PutThing]
}

@http(method: "GET", uri: "/thing/{thingId}")
@readonly
@examples([
    {
        title: "A thing"
        input: { thingId: "abc-123", traceId: "trace-1" }
        output: {
            displayName: "Widget"
            owner: { firstName: "Ada", lastName: "Lovelace" }
            tags: [{ tagKey: "color", tagValue: "red" }]
            kind: { bySku: { skuCode: "SKU-1" } }
            requestId: "req-1"
        }
    }
    {
        title: "Missing thing"
        input: { thingId: "nope-1" }
        error: {
            shapeId: ThingNotFound
            content: { errorMessage: "no such thing", thingId: "nope-1" }
        }
    }
])
operation GetThing {
    input := {
        @httpLabel
        @required
        thingId: String

        @httpHeader("X-Trace-Id")
        traceId: String
    }
    output := {
        @required
        @jsonName("display_name")
        displayName: String

        @jsonName("owner_info")
        owner: Person

        tags: Tags

        kind: Kind

        @httpHeader("X-Request-Id")
        requestId: String
    }
    errors: [ThingNotFound]
}

@http(method: "PUT", uri: "/thing/{thingId}")
@idempotent
@examples([
    {
        title: "Replace a thing"
        input: { thingId: "abc-123", body: { firstName: "Grace", lastName: "Hopper" } }
    }
])
operation PutThing {
    input := {
        @httpLabel
        @required
        thingId: String

        @httpPayload
        body: Person
    }
}

structure Person {
    @required
    @jsonName("first_name")
    firstName: String

    @required
    @jsonName("last_name")
    lastName: String
}

list Tags {
    member: Tag
}

structure Tag {
    @jsonName("tag_key")
    tagKey: String

    @jsonName("tag_value")
    tagValue: String
}

union Kind {
    @jsonName("by_sku")
    bySku: Sku
}

structure Sku {
    @jsonName("sku_code")
    skuCode: String
}

@error("client")
@httpError(404)
structure ThingNotFound {
    @required
    @jsonName("error_message")
    errorMessage: String

    @jsonName("thing_id")
    thingId: String
}
