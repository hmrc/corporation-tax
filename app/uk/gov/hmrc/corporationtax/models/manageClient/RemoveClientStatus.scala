package uk.gov.hmrc.corporationtax.models.manageClient

import play.api.libs.json.{Json, OFormat}

case class RemoveClientStatus(
  removed: Boolean,
  message: String
)

object RemoveClientStatus {
  implicit val format: OFormat[RemoveClientStatus] = Json.format[RemoveClientStatus]
}
