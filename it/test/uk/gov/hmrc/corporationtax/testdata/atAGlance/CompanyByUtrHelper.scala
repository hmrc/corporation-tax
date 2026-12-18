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

package uk.gov.hmrc.corporationtax.testdata.atAGlance

import uk.gov.hmrc.corporationtax.models.atAGlance.{Company, CompanyByUtr}

import scala.concurrent.Future

trait CompanyByUtrHelper {

  val emptyCompany: CompanyByUtr = CompanyByUtr(
    companyByUtr = List.empty
  )

  val singleFullCompany: CompanyByUtr = CompanyByUtr(List(
    Company(
      utr = "7830308806",
      crn = Some("12345678"),
      companyName = Some("Acme Trading Ltd"),
      irAgentId = Some("123456"),
      agentOwnRef = Some("ACME-001")
    )
  )
  )

  val singleMinimalCompany: CompanyByUtr = CompanyByUtr(List(
    Company(
      utr = "6423400194",
      crn = None,
      companyName = None,
      irAgentId = None,
      agentOwnRef = None
    )
  )
  )

  val multipleMixedCompanies: CompanyByUtr = CompanyByUtr(List(
    Company(
      utr = "1234567890",
      crn = None,
      companyName = None,
      irAgentId = None,
      agentOwnRef = None
    ),
    Company(
      utr = "1234567890",
      crn = Some("12345678"),
      companyName = Some("Acme Trading Ltd"),
      irAgentId = Some("123456"),
      agentOwnRef = Some("ACME-001")
    ),
    Company(
      utr = "1234567890",
      crn = None,
      companyName = Some("Trading Ltd"),
      irAgentId = None,
      agentOwnRef = None
    ),
    Company(
      utr = "1234567890",
      crn = None,
      companyName = None,
      irAgentId = None,
      agentOwnRef = Some("TRADING123")
    )
  )
  )

  def getCompanyByUtr(taxRef: Long): Future[CompanyByUtr] =
    taxRef match {
      case 1234567890L => Future.successful(emptyCompany)
      case 7830308806L => Future.successful(singleFullCompany)
      case 9876543210L => Future.failed(new Exception("Simulated failure"))
      case 6423400194L => Future.successful(singleMinimalCompany)
      case _                                            => Future.successful(multipleMixedCompanies)
    }
}
