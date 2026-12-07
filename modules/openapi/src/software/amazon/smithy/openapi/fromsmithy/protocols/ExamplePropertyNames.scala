/* Copyright 2022 Disney Streaming
 *
 * Licensed under the Tomorrow Open Source Technology License, Version 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://disneystreaming.github.io/TOST-1.0.txt
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package software.amazon.smithy.openapi.fromsmithy.protocols

import software.amazon.smithy.model.Model
import software.amazon.smithy.model.node._
import software.amazon.smithy.model.shapes._
import software.amazon.smithy.openapi.fromsmithy.Context

import java.util
import scala.jdk.CollectionConverters._

/** Rewrites an example value so that its object keys are the property names the
  * schema beside it uses. Examples are authored with Smithy member names,
  * because that is what the examples validator checks them against, while the
  * schema names each property through the converter's naming strategy
  * (`jsonName` under the default settings).
  *
  * Only keys are rewritten, at every depth the shape describes. A key that does
  * not name a member of the shape is kept as written, unless it spells the
  * property name of a member that is also present: the member's value is the
  * one the schema describes, so it wins. Values are not restructured for
  * alloy's union encodings (`@discriminated`, `@untagged`), whose schemas
  * differ from the tagged form that examples are validated against.
  *
  * @param propertyName
  *   the name the schema gave a member's property, normally
  *   `JsonSchemaConverter.toPropertyName`
  */
private[protocols] final class ExamplePropertyNames(
    model: Model,
    propertyName: MemberShape => String
) {

  def rename(shape: Shape, node: Node): Node =
    shape match {
      case member: MemberShape =>
        rename(model.expectShape(member.getTarget), node)
      case structure: StructureShape =>
        renameObject(structure.getAllMembers, node)
      case union: UnionShape =>
        renameObject(union.getAllMembers, node)
      case collection: CollectionShape =>
        node.asArrayNode.asScala match {
          case Some(array) =>
            val elements =
              array.getElements.asScala.map(rename(collection.getMember, _))
            Node.fromNodes(elements.asJava)
          case None => node
        }
      case map: MapShape =>
        node.asObjectNode.asScala match {
          case Some(obj) =>
            val builder = Node.objectNodeBuilder
            obj.getMembers.asScala.foreach { case (key, value) =>
              builder.withMember(key, rename(map.getValue, value))
            }
            builder.build
          case None => node
        }
      case _ => node
    }

  private def renameObject(
      members: util.Map[String, MemberShape],
      node: Node
  ): Node =
    node.asObjectNode.asScala match {
      case Some(obj) =>
        val entries = obj.getMembers.asScala.toList.map { case (key, value) =>
          (key, Option(members.get(key.getValue)), value)
        }
        val taken = entries.collect { case (_, Some(member), _) =>
          propertyName(member)
        }.toSet
        val builder = Node.objectNodeBuilder
        entries.foreach {
          case (_, Some(member), value) =>
            builder.withMember(propertyName(member), rename(member, value))
          case (key, None, value) =>
            if (!taken(key.getValue)) builder.withMember(key, value)
        }
        builder.build
      case None => node
    }
}

private[protocols] object ExamplePropertyNames {

  def apply(context: Context[_]): ExamplePropertyNames = {
    val converter = context.getJsonSchemaConverter
    new ExamplePropertyNames(context.getModel, converter.toPropertyName(_))
  }
}
