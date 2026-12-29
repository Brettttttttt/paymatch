variable "region" {
  description = "Singapore, the closest full region to most visitors"
  default     = "ap-southeast-1"
}

variable "bundle" {
  description = "The Lightsail size. This one has 2 GB of memory"
  default     = "small_3_0"
}

variable "monthly_budget_usd" {
  description = "An alert is sent before this is reached. It does not stop spending"
  default     = "20"
}

variable "admin_public_key" {
  description = "The SSH public key of the person who looks after the server"
  type        = string
}

variable "alert_email" {
  description = "Where the budget alerts go. Keep it in terraform.tfvars, which is never committed"
  type        = string
}
