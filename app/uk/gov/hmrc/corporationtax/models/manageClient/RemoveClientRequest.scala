package uk.gov.hmrc.corporationtax.models.manageClient

import play.api.libs.json.*
import play.api.libs.json.{JsError, JsValue, Json}
import play.api.mvc.AnyContent

case class RemoveClientRequest(
  utr: String
)

object RemoveClientRequest {
  private val reads: Reads[RemoveClientRequest] = Json
    .reads[RemoveClientRequest]

  private val writes: OWrites[RemoveClientRequest] = Json.writes[RemoveClientRequest]

  given OFormat[RemoveClientRequest] = OFormat(reads, writes)
  
  def toRemoveClientRequest(jsonBody : Option[JsValue]): RemoveClientRequest = {
    RemoveClientRequest(
      utr = jsonBody.map(item => item.).getOrElse("")
    )
  }
}
