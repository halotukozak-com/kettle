package kettle.consumer.opdefault

import kettle.sample.*

object Consumer {
  def plain = PlainReq("GET", "/a").uri
  def named = NamedReq("GET", "/a").uri
  def overloads = OverloadsReq("GET", "/a").uri
  def two = TwoReq("GET", "/a").uri
  def cls = ClsReq("GET", "/a").uri
  def obj = Obj("GET", "/a")
  def run: String = plain + named + overloads + two + cls + obj
}
