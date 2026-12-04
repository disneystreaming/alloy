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

import java.util
import scala.jdk.CollectionConverters._

/** Rewrites an example value so that its object keys are the property names the
  * schema beside it uses. Examples are authored with Smithy member names,
  * because that is what the examples validator checks them against, while the
  * schema names each property through the converter's naming strategy
  * (`jsonName` under the default settings). Keys that do not name a member of
  * the shape are kept as written.
  *
  * @param propertyName
  *   the name the schema gave a member's property, normally
  *   `JsonSchemaConverter.toPropertyName`
  */
private[protocols] object JsonNameExamples {

  def rename(
      model: Model,
      propertyName: MemberShape => String,
      shape: Shape,
      node: Node
  ): Node =
    shape match {
      case member: MemberShape =>
        rename(model, propertyName, model.expectShape(member.getTarget), node)
      case structure: StructureShape =>
        renameObject(model, propertyName, structure.getAllMembers, node)
      case union: UnionShape =>
        renameObject(model, propertyName, union.getAllMembers, node)
      case collection: CollectionShape =>
        node.asArrayNode.asScala match {
          case Some(array) =>
            val elements = array.getElements.asScala.map(element =>
              rename(model, propertyName, collection.getMember, element)
            )
            Node.fromNodes(elements.asJava)
          case None => node
        }
      case map: MapShape =>
        node.asObjectNode.asScala match {
          case Some(obj) =>
            val builder = Node.objectNodeBuilder
            obj.getMembers.asScala.foreach { case (key, value) =>
              builder.withMember(
                key,
                rename(model, propertyName, map.getValue, value)
              )
            }
            builder.build
          case None => node
        }
      case _ => node
    }

  private def renameObject(
      model: Model,
      propertyName: MemberShape => String,
      members: util.Map[String, MemberShape],
      node: Node
  ): Node =
    node.asObjectNode.asScala match {
      case Some(obj) =>
        val builder = Node.objectNodeBuilder
        obj.getMembers.asScala.foreach { case (key, value) =>
          Option(members.get(key.getValue)) match {
            case Some(member) =>
              builder.withMember(
                propertyName(member),
                rename(model, propertyName, member, value)
              )
            case None =>
              builder.withMember(key, value)
          }
        }
        builder.build
      case None => node
    }
}
