### Documentation trait

The traits described in this document are meant to capture information for documentation purposes. No protocol is expected to support them, but some tooling
may make use of them.

#### alloy#dataExamples

This trait allows you to provide concrete examples of what instances of a given shape will look like. There are three different formats that examples can be provided in: smithy, json, or string.

- Smithy format: Here you will define your examples to match the format of the shape the trait is on. The format must match exactly, and must not include protocol specific information such as `jsonName`. A validator is run on this format type to make sure the data matches the shape it is on.
- Json format: This format is similar to the smithy one, except you can put anything you want in the contents of the JSON. This means you can include protocol-specific pieces such as taking into account the `jsonName` trait.
- String format: This is just a string that is not validated. This format is most useful for protocols that do not support JSON.

```smithy
@dataExamples([
  {
    smithy: {
      name: "Emily",
      age: 64
    }
  },
  {
    json: {
      fullName: "Allison",
      age: 22
    }
  },
  {
    string: "{ fullName: \"Sarah\" }"
  }
])
structure User {
    @jsonName("fullName")
    name: String
    age: Integer
}
```

#### alloy#uncheckedExamples

A version of `smithy.api#examples` whose `input` and `output` are documents, so they are not validated against the operation's shapes.

```smithy
@uncheckedExamples([
  {
    title: "A user",
    input: { id: "u-1" },
    output: { fullName: "Allison", age: 22 }
  }
])
operation GetUser {
    input: GetUserInput,
    output: User
}
```

#### Operation examples in OpenAPI

Operation examples, whether `smithy.api#examples` or `alloy#uncheckedExamples`, are written with Smithy member names, which is what the `@examples` validator checks them against. The OpenAPI conversion renders each example beside the schema of the parameter, header or body it belongs to, with its object keys renamed to that schema's property names (the `jsonName` under the default settings) at every depth. Keys that do not name a member, such as the contents of a `Document` member or an unchecked example already written in wire form, are kept as written. Only keys are rewritten: the value of a union encoded with `@discriminated` or `@untagged` is not restructured to match that encoding.

#### alloy.openapi#openapiExtensions

OpenAPI has support for [extensions](https://swagger.io/docs/specification/openapi-extensions). You can use this trait to capture similar bits of free-form information that may
not otherwise be represented in smithy-traits.

```smithy
@openapiExtensions(
  "x-foo": "bar"
)
list StringList {
  member: String
}
```

#### alloy.openapi#summary

Openapi has a `summary` field for operations that provides a short description of what the operation does.
The `alloy.openapi#summary` trait allows you to provide a short summary of an operation.

```smithy
@summary("This operation retrieves the current weather for a given city.")
operation GetCurrentWeather {
    input: GetCurrentWeatherInput,
    output: GetCurrentWeatherOutput
}
```
