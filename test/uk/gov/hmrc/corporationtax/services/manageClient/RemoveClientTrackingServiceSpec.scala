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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito
import org.mockito.Mockito.{times, verify, verifyNoInteractions, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.mockito.MockitoSugar.mock
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.helpers.manageClient.RemoveClientTrackingHelper
import uk.gov.hmrc.corporationtax.models.manageClient.EnqueueClobRequest
import uk.gov.hmrc.corporationtax.services.overarching.EnqueueLongService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class RemoveClientTrackingServiceSpec
    extends AnyWordSpec
    with Matchers
    with ScalaFutures
    with MockitoSugar
    with RemoveClientTrackingHelper {

  private trait Setup {
    private val cc: ControllerComponents = stubControllerComponents()
    implicit val hc: HeaderCarrier       = HeaderCarrier()
    implicit val ec: ExecutionContext    = cc.executionContext

    val mockEnqueueMessageHeaderService: EnqueueMessageHeaderService = mock[EnqueueMessageHeaderService]
    val mockEnqueueClobService: EnqueueClobService                   = mock[EnqueueClobService]
    val mockEnqueueLongService: EnqueueLongService                   = mock[EnqueueLongService]
    val removeClientTrackingService                                  = new RemoveClientTrackingService(
      mockEnqueueMessageHeaderService,
      mockEnqueueClobService,
      mockEnqueueLongService,
      fixedClock
    )
  }

  "removeClientTracking" should {

    "delegate to enqueue services and successfully return true Remove Client Tracking Status" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeader))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueClob))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueLong))

      val result = removeClientTrackingService
        .removeClientTracking(agentCode, utr, credentialId)
        .futureValue

      result shouldBe trueStatus

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verify(mockEnqueueClobService, times(7)).enqueueClob(any[EnqueueClobRequest])(any[HeaderCarrier])
      verify(mockEnqueueLongService).postEnqueueLong(enqueueLongRequest)
    }

    "propagate any errors when messageID in does not match messageID out from EnqueueClob calls" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeader))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueClob.copy(messageID = 67890)))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueLong))

      val ex = intercept[RuntimeException] {
        removeClientTrackingService
          .removeClientTracking(agentCode, utr, credentialId)
          .futureValue
      }

      ex.getMessage should include("MessageId could not be validated for Enqueue Clob responses")

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verify(mockEnqueueClobService, times(1)).enqueueClob(any[EnqueueClobRequest])(any[HeaderCarrier])
      verifyNoInteractions(mockEnqueueLongService)
    }

    "propagate any errors when messageID in does not match messageID out from EnqueueLong calls" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeader))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueClob))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueLong.copy(messageID = 67890)))

      val ex = intercept[RuntimeException] {
        removeClientTrackingService
          .removeClientTracking(agentCode, utr, credentialId)
          .futureValue
      }

      ex.getMessage should include("MessageId could not be validated for Enqueue Long responses")

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verify(mockEnqueueClobService, times(7)).enqueueClob(any[EnqueueClobRequest])(any[HeaderCarrier])
      verify(mockEnqueueLongService).postEnqueueLong(enqueueLongRequest)
    }

    "propagate any errors when messageID out is less than 0" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeader.copy(messageID = -1)))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueClob))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueLong))

      val ex = intercept[RuntimeException] {
        removeClientTrackingService
          .removeClientTracking(agentCode, utr, credentialId)
          .futureValue
      }

      ex.getMessage should include("MessageId was less than 0")

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verifyNoInteractions(mockEnqueueClobService)
      verifyNoInteractions(mockEnqueueLongService)
    }

    "propagate any errors or exceptions from the EnqueueMessageHeaderService" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("error")))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueClob))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueLong))

      val ex = intercept[RuntimeException] {
        removeClientTrackingService
          .removeClientTracking(agentCode, utr, credentialId)
          .futureValue
      }

      ex.getMessage should include("error")

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verifyNoInteractions(mockEnqueueClobService)
      verifyNoInteractions(mockEnqueueLongService)
    }

    "propagate any errors or exceptions from the EnqueueClobService" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeader))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("error")))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueLong))

      val ex = intercept[RuntimeException] {
        removeClientTrackingService
          .removeClientTracking(agentCode, utr, credentialId)
          .futureValue
      }

      ex.getMessage should include("error")

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verify(mockEnqueueClobService, times(1)).enqueueClob(any[EnqueueClobRequest])(any[HeaderCarrier])
      verifyNoInteractions(mockEnqueueLongService)
    }

    "propagate any errors or exceptions from the EnqueueLongService" in new Setup {
      when(mockEnqueueMessageHeaderService.enqueueMessageHeader(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueMessageHeader))
      when(mockEnqueueClobService.enqueueClob(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(enqueueClob))
      when(mockEnqueueLongService.postEnqueueLong(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("error")))

      val ex = intercept[RuntimeException] {
        removeClientTrackingService
          .removeClientTracking(agentCode, utr, credentialId)
          .futureValue
      }

      ex.getMessage should include("error")

      verify(mockEnqueueMessageHeaderService).enqueueMessageHeader(enqueueMessageHeaderRequest)
      verify(mockEnqueueClobService, times(7)).enqueueClob(any[EnqueueClobRequest])(any[HeaderCarrier])
      verify(mockEnqueueLongService).postEnqueueLong(enqueueLongRequest)
    }
  }
}
