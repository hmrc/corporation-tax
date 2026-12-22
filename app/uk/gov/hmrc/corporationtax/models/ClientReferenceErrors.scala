/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.corporationtax.models

sealed trait RemoveClientError {
  val message: String
}

sealed trait RemoveClientErrors extends RemoveClientError

case class RemoveClientSizeGreaterThanOneError(value: String) extends RemoveClientErrors {
  val message = s"Requested response has multiple clients: $value"
}

case class RemoveClientEmptyError(value: String) extends RemoveClientErrors {
  val message = s"Requested response has no clients: $value"
}

case class RemoveClientUnauthorisedErrors(value: String) extends RemoveClientErrors {
  val message = s"Requested Client is not accessible: $value"
}

//These errors are converted into Future.failed in the service
sealed trait RemoveClientInternalErrors extends RemoveClientError

case class RemoveClientUnparsableUtrError(value: String) extends RemoveClientInternalErrors {
  val message = s"The given UTR cannot be parsed into Long: $value"
}

case class RemoveClientInvalidMessageStateError(value: String) extends RemoveClientInternalErrors {
  val message = s"Invalid state for messageId: $value"
}
