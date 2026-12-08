package uk.gov.hmrc.corporationtax.models

sealed trait ChangeClientReferenceErrors {
  val message: String
}

sealed trait ClientReferenceErrors extends ChangeClientReferenceErrors

case class ClientSizeGreaterThanOne(value: String) extends ClientReferenceErrors {
  val message = s"Client size is greater than one: $value"
}

case class HasNoClientErrors(value: String) extends ClientReferenceErrors {
  val message = s"Client is not accessible: $value"
}

case class InvalidMessageStateError(value: String) extends ClientReferenceErrors {
  val message = s"Invalid state for messageId: $value"
}
