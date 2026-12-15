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

package uk.gov.hmrc.corporationtax.services.manageClient

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.models.manageClient.*
import uk.gov.hmrc.corporationtax.models.{
  ChangeClientReferenceErrors, ClientSizeGreaterThanOneError, EmptyClientError, HasClientResponse, HasNoClientErrors,
  InvalidMessageStateError, UnparsableUtrError
}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.corporationtax.services.clientExchangeProxy.SystemException
import uk.gov.hmrc.corporationtax.utils.EmptyAndZeroConstants.emptyString
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class ChangeClientReferenceServiceSpec extends AnyWordSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait Fixture {
    private val cc: ControllerComponents = stubControllerComponents()
    implicit val hc: HeaderCarrier       = HeaderCarrier()
    implicit val ec: ExecutionContext    = cc.executionContext

    val irAgentReference: String = "STN001"
    val credentialId: String     = "937663"

    val primaryKnownFactKey = "PrimaryKnownFact"
    val utr                 = "876363"

    val serviceKey   = "Service"
    val serviceValue = "CT"

    val agentOwnRefKey              = "AgentOwnRef"
    val agentReferenceValue: String = "873626"

    val mockClientsByUTRService: GetClientsByUtrService              = mock[GetClientsByUtrService]
    val mockHasClientService: HasClientService                       = mock[HasClientService]
    val mockEnqueueMessageHeaderService: EnqueueMessageHeaderService = mock[EnqueueMessageHeaderService]
    val mockEnqueueClobService: EnqueueClobService                   = mock[EnqueueClobService]

    val service = new ChangeClientReferenceService(
      mockClientsByUTRService,
      mockHasClientService,
      mockEnqueueMessageHeaderService,
      mockEnqueueClobService
    )

  }

  "changeClientReference" should {

    "return Right(ChangeClientReferenceResponse(changeStatus = true) when ClientsByUTRService, HasClientService, EnqueueMessageHeaderService and EnqueueClobService call succeeds" in new Fixture {

      val messageId: Int = 12345

      val singleClient: AllClients = AllClients(
        clientCount = 1,
        clientList = List(
          ClientList(
            utr = "12345",
            companyRegNo = Some("01234A"),
            companyName = "ABC Limited",
            agentOwnRef = Some("ABC10")
          )
        ),
        clientNameStartChars = List(
          "A"
        )
      )

      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(singleClient))

      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(HasClientResponse(status = true)))

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(EnqueueMessageHeaderResponse(messageId)))

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.changeClientReference(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

      result shouldBe Right(ChangeClientReferenceResponse(changeStatus = true))

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verify(mockEnqueueClobService, times(3)).enqueueClob(any())(any[HeaderCarrier])

      verifyNoMoreInteractions(mockClientsByUTRService)

    }
    "return Left(errors)" should {
      "return Left(ClientSizeGreaterThanOne) when ClientsByUTRService return multiple clients" in new Fixture {
        val multipleClients: AllClients = AllClients(
          clientCount = 2,
          clientList = List(
            ClientList(
              utr = "12345",
              companyRegNo = Some("01234A"),
              companyName = "ABC Limited",
              agentOwnRef = Some("ABC10")
            ),
            ClientList(
              utr = "12345",
              companyRegNo = Some("01234A"),
              companyName = "ABC Limited",
              agentOwnRef = Some("ABC10")
            )
          ),
          clientNameStartChars = List(
            "A"
          )
        )

        when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(multipleClients))

        val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
          service.changeClientReference(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

        result shouldBe Left(
          ClientSizeGreaterThanOneError("Multiple clients found")
        )

        verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
        verifyNoInteractions(mockHasClientService)
        verifyNoInteractions(mockEnqueueMessageHeaderService)
        verifyNoInteractions(mockEnqueueClobService)

        verifyNoMoreInteractions(mockClientsByUTRService)

      }
      "return Left(HasNoClientErrors) when hasClientService returns false" in new Fixture {
        val singleClient: AllClients = AllClients(
          clientCount = 2,
          clientList = List(
            ClientList(
              utr = "12345",
              companyRegNo = Some("01234A"),
              companyName = "ABC Limited",
              agentOwnRef = Some("ABC10")
            )
          ),
          clientNameStartChars = List(
            "A"
          )
        )

        when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(singleClient))

        when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(HasClientResponse(status = false)))

        val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
          service.changeClientReference(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

        result shouldBe Left(
          HasNoClientErrors("Cannot find the requested client")
        )

        verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
        verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
        verifyNoInteractions(mockEnqueueMessageHeaderService)
        verifyNoInteractions(mockEnqueueClobService)

        verifyNoMoreInteractions(mockClientsByUTRService)
        verifyNoMoreInteractions(mockHasClientService)

      }
      "return IllegalStateException when the client's UTR cannot be parsed into Long" in new Fixture {
        val singleClient: AllClients = AllClients(
          clientCount = 2,
          clientList = List(
            ClientList(
              utr = "12345lKHW", // invalidUTR
              companyRegNo = Some("01234A"),
              companyName = "ABC Limited",
              agentOwnRef = Some("ABC10")
            )
          ),
          clientNameStartChars = List(
            "A"
          )
        )

        when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(singleClient))

        val ex: Throwable =
          service.changeClientReference(irAgentReference, credentialId, utr, agentReferenceValue).failed.futureValue

        ex shouldBe a[IllegalStateException]

        verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
        verifyNoInteractions(mockEnqueueMessageHeaderService)
        verifyNoInteractions(mockEnqueueClobService)

        verifyNoMoreInteractions(mockClientsByUTRService)

      }
    }
    "return SystemException when subsequent calls return Left(InvalidMessageStateError)" in new Fixture {
      val messageId: Int = -12345

      val singleClient: AllClients = AllClients(
        clientCount = 1,
        clientList = List(
          ClientList(
            utr = "12345",
            companyRegNo = Some("01234A"),
            companyName = "ABC Limited",
            agentOwnRef = Some("ABC10")
          )
        ),
        clientNameStartChars = List(
          "A"
        )
      )

      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(singleClient))

      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(HasClientResponse(status = true)))

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(EnqueueMessageHeaderResponse(messageId)))

      val ex: Throwable =
        service.changeClientReference(irAgentReference, credentialId, utr, agentReferenceValue).failed.futureValue

      ex shouldBe a[SystemException]

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])

      verifyNoMoreInteractions(mockClientsByUTRService)
      verifyNoMoreInteractions(mockHasClientService)
      verifyNoMoreInteractions(mockEnqueueMessageHeaderService)

      verifyNoInteractions(mockEnqueueClobService)

    }
    "return Exception when any of the service calls fails" in new Fixture {

      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Boom")))

      val ex: Exception = intercept[Exception] {
        service.changeClientReference(irAgentReference, credentialId, utr, agentReferenceValue).futureValue
      }

      ex.getMessage should include("Boom")

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verifyNoInteractions(mockHasClientService)
      verifyNoInteractions(mockEnqueueMessageHeaderService)
      verifyNoInteractions(mockEnqueueClobService)

      verifyNoMoreInteractions(mockClientsByUTRService)

    }

  }

  "callGetClientsByUTR" should {
    "return Left(ClientSizeGreaterThanOne) when multiple clients are found" in new Fixture {
      val multipleClientListAllClients: AllClients = AllClients(
        clientCount = 2,
        clientList = List(
          ClientList(
            utr = "12345",
            companyRegNo = Some("01234A"),
            companyName = "ABC Limited",
            agentOwnRef = Some("ABC10")
          ),
          ClientList(
            utr = "67890",
            companyRegNo = Some("6789B"),
            companyName = "DEF Limited",
            agentOwnRef = Some("DEF10")
          )
        ),
        clientNameStartChars = List(
          "A",
          "D"
        )
      )
      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(multipleClientListAllClients))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callGetClientsByUTR(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

      result shouldBe Left(
        ClientSizeGreaterThanOneError("Multiple clients found")
      )

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockClientsByUTRService)
    }
    "return Left(EmptyClientResponse) when no clients are found" in new Fixture {
      val emptyClientResponse: AllClients = AllClients(
        clientCount = 0,
        clientList = List.empty,
        clientNameStartChars = List.empty
      )
      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(emptyClientResponse))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callGetClientsByUTR(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

      result shouldBe Left(
        EmptyClientError("Client list is empty")
      )

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockClientsByUTRService)
    }

    "return Left(UnparsableUtrError) when the UTR is in invalid format" in new Fixture {
      val singleClient: AllClients = AllClients(
        clientCount = 2,
        clientList = List(
          ClientList(
            utr = "12345ABC", // invalid UTR
            companyRegNo = Some("01234A"),
            companyName = "ABC Limited",
            agentOwnRef = Some("ABC10")
          )
        ),
        clientNameStartChars = List(
          "A"
        )
      )

      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(singleClient))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callGetClientsByUTR(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

      result shouldBe Left(
        UnparsableUtrError("Client's Utr couldn't be parsed into Long")
      )

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockClientsByUTRService)

    }

    "should invoke HasClient service and return Right(ChangeClientReferenceResponse(changeStatus = true) when only one client is found and Client's UTR can be parsed into Long and successive calls pass" in new Fixture {
      val messageId: Int = 12345

      val singleClient: AllClients = AllClients(
        clientCount = 1,
        clientList = List(
          ClientList(
            utr = "12345",
            companyRegNo = Some("01234A"),
            companyName = "ABC Limited",
            agentOwnRef = Some("ABC10")
          )
        ),
        clientNameStartChars = List(
          "A"
        )
      )

      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(singleClient))

      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(HasClientResponse(status = true)))

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(EnqueueMessageHeaderResponse(messageId)))

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callGetClientsByUTR(irAgentReference, credentialId, utr, agentReferenceValue).futureValue

      result shouldBe Right(ChangeClientReferenceResponse(changeStatus = true))

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verify(mockEnqueueClobService, times(3)).enqueueClob(any())(any[HeaderCarrier])

      verifyNoMoreInteractions(mockClientsByUTRService)

    }

    "return exception when ClientsByUTRService throws an exception" in new Fixture {
      when(mockClientsByUTRService.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Boom")))

      val ex: Exception = intercept[Exception] {
        service.callGetClientsByUTR(irAgentReference, credentialId, utr, agentReferenceValue).futureValue
      }

      ex.getMessage should include("Boom")

      verify(mockClientsByUTRService, times(1)).getClientByUtr(any(), any(), any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockClientsByUTRService)

    }
  }

  "callHasClient" should {
    "return Left(HasNoClientErrors) if the agent doesn't have the requested Client" in new Fixture {

      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(HasClientResponse(status = false)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callHasClient(utr.toLong, irAgentReference, credentialId, agentReferenceValue).futureValue

      result shouldBe Left(
        HasNoClientErrors("Cannot find the requested client")
      )

      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockHasClientService)
    }

    "should invoke EnqueueMessageHeaderService and return Right(ChangeClientReferenceResponse(changeStatus= true)) if the client belongs to the Agent and successive calls succeeds" in new Fixture {
      val messageId: Int = 12345

      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(HasClientResponse(status = true)))

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(EnqueueMessageHeaderResponse(messageId)))

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callHasClient(utr.toLong, irAgentReference, credentialId, agentReferenceValue).futureValue

      result shouldBe Right(ChangeClientReferenceResponse(changeStatus = true))

      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verify(mockEnqueueClobService, times(3)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockHasClientService)
      verifyNoMoreInteractions(mockEnqueueMessageHeaderService)
    }
    "should throw an Exception when EnqueueMessageHeaderService returns an Exception" in new Fixture {

      when(mockHasClientService.hasClient(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Boom")))

      val ex: Exception = intercept[Exception] {
        service.callHasClient(utr.toLong, irAgentReference, credentialId, agentReferenceValue).futureValue
      }

      ex.getMessage should include("Boom")

      verify(mockHasClientService, times(1)).hasClient(any(), any(), any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockHasClientService)
    }
  }

  "callEnqueueMessageHeaderService" should {

    "return Left(InvalidMessageStateError) if the messageId is negative" in new Fixture {
      val messageId: Int = -12345

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(EnqueueMessageHeaderResponse(messageId)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callEnqueueMessageHeaderService(utr, agentReferenceValue).futureValue

      result shouldBe Left(
        InvalidMessageStateError("messageIdOut is negative")
      )

      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueMessageHeaderService)
    }

    "should invoke EnqueueClobService when the messageId is positive from EnqueueMessageHeaderService" in new Fixture {
      val messageId: Int = 12345

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(EnqueueMessageHeaderResponse(messageId)))

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callEnqueueMessageHeaderService(utr, agentReferenceValue).futureValue

      result shouldBe Right(ChangeClientReferenceResponse(changeStatus = true))

      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verify(mockEnqueueClobService, times(3)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueMessageHeaderService)
    }

    "should throw an Exception when EnqueueMessageHeaderService returns an exception" in new Fixture {
      val messageIdOut: Int = 98765

      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Boom")))

      val ex: Exception = intercept[Exception] {
        service.callEnqueueMessageHeaderService(utr, agentReferenceValue).futureValue
      }

      ex.getMessage should include("Boom")

      verify(mockEnqueueMessageHeaderService, times(1)).enqueueMessageHeader(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueMessageHeaderService)
    }

  }

  "callEnqueueClobService" should {

    "return Left(InvalidMessageStateError) If enqueueClob returns Left(InvalidMessageStateError)" in new Fixture {
      val messageIdOut: Int = -76552

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageIdOut)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callEnqueueClobService(12345, "124132", "876363").futureValue

      result shouldBe Left(
        InvalidMessageStateError("messageIdIn and messageIdOut are not equal or messageIdOut is negative")
      )

      verify(mockEnqueueClobService, times(1)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueClobService)
    }

    "return Right(ChangeClientReferenceResponse) when all 3 calls succeeds " in new Fixture {
      val messageId: Int = 76552

      val enqueueClobRequestObjectPrimaryKnownFact: EnqueueClobRequest =
        service.constructEnqueueClobRequestObject(messageId, primaryKnownFactKey, utr)
      val enqueueClobRequestObjectService: EnqueueClobRequest          =
        service.constructEnqueueClobRequestObject(messageId, serviceKey, serviceValue)
      val enqueueClobRequestAgentReference: EnqueueClobRequest         =
        service.constructEnqueueClobRequestObject(messageId, agentOwnRefKey, agentReferenceValue)

      when(mockEnqueueClobService.enqueueClob(eqTo(enqueueClobRequestObjectPrimaryKnownFact))(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      when(mockEnqueueClobService.enqueueClob(eqTo(enqueueClobRequestObjectService))(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      when(mockEnqueueClobService.enqueueClob(eqTo(enqueueClobRequestAgentReference))(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageId)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.callEnqueueClobService(messageId, agentReferenceValue, utr).futureValue

      result shouldBe Right(ChangeClientReferenceResponse(changeStatus = true))

      verify(mockEnqueueClobService, times(3)).enqueueClob(any())(any[HeaderCarrier])

      verify(mockEnqueueClobService, times(1)).enqueueClob(eqTo(enqueueClobRequestObjectPrimaryKnownFact))(
        any[HeaderCarrier]
      )
      verify(mockEnqueueClobService, times(1)).enqueueClob(eqTo(enqueueClobRequestObjectService))(any[HeaderCarrier])
      verify(mockEnqueueClobService, times(1)).enqueueClob(eqTo(enqueueClobRequestAgentReference))(any[HeaderCarrier])

    }

    "should throw an Exception when EnqueueClobService returns an exception" in new Fixture {
      val messageIdOut: Int = 98765

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Boom")))

      val ex: Exception = intercept[Exception] {
        service.callEnqueueClobService(98765, "9837373", "003883").futureValue
      }

      ex.getMessage should include("Boom")

      verify(mockEnqueueClobService, times(1)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueClobService)
    }

  }

  "enqueueClob" should {

    "return Left(InvalidMessageStateError) when messageIdOut is negative " in new Fixture {
      val messageIdOut: Int = -76552

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageIdOut)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.enqueueClob(12345, "PrimaryKnownFact", "876353").futureValue

      result shouldBe Left(
        InvalidMessageStateError("messageIdIn and messageIdOut are not equal or messageIdOut is negative")
      )

      verify(mockEnqueueClobService, times(1)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueClobService)

    }
    "return Left(InvalidMessageStateError) when messageIdIn and messageIdOut are not equal" in new Fixture {
      val messageIdOut: Int = 98765

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageIdOut)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.enqueueClob(12345, "PrimaryKnownFact", "876353").futureValue

      result shouldBe Left(
        InvalidMessageStateError("messageIdIn and messageIdOut are not equal or messageIdOut is negative")
      )

      verify(mockEnqueueClobService, times(1)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueClobService)
    }

    "return Right(ChangeClientReferenceResponse) when messageIdIn and messageIdOut are equal" in new Fixture {
      val messageIdOut: Int = 98765

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(Enqueue(messageIdOut)))

      val result: Either[ChangeClientReferenceErrors, ChangeClientReferenceResponse] =
        service.enqueueClob(98765, "PrimaryKnownFact", "876353").futureValue

      result shouldBe Right(ChangeClientReferenceResponse(changeStatus = true))

      verify(mockEnqueueClobService, times(1)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueClobService)
    }

    "should throw an Exception when EnqueueClobService returns an exception" in new Fixture {
      val messageIdOut: Int = 98765

      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("Boom")))

      val ex: Exception = intercept[Exception] {
        service.enqueueClob(98765, "Service", "CT").futureValue
      }

      ex.getMessage should include("Boom")

      verify(mockEnqueueClobService, times(1)).enqueueClob(any())(any[HeaderCarrier])
      verifyNoMoreInteractions(mockEnqueueClobService)
    }

  }

  "constructEnqueueClobRequestObject" should {

    "should construct the request object accordingly based on input keys and values" in new Fixture {

      val expectedEnqueueClobRequest: EnqueueClobRequest = EnqueueClobRequest(
        messageIdIn = 12345,
        sender = "Portal",
        queue = "AGTAUTH",
        replyQueue = emptyString,
        correlationId = emptyString,
        filter = "UpdateAgentOwnReference",
        key = "Agent",
        clob = "855"
      )

      val result: EnqueueClobRequest = service.constructEnqueueClobRequestObject(12345, "Agent", "855")

      result shouldBe expectedEnqueueClobRequest

    }

  }

  "parseStringIntoLong" should {

    "return None if the utr cannot be parsed Long" in new Fixture {

      val invalidUTR = "AY988922"

      val result: Option[Long] = service.parseStringIntoLong(invalidUTR)

      result shouldBe None

    }

    "return Some(utr) if the utr can be parsed into Long" in new Fixture {

      val validUTR = "988922"

      val result: Option[Long] = service.parseStringIntoLong(validUTR)

      result shouldBe Some(988922)

    }

  }

}
