# One small server with a fixed monthly price, and an email when spending gets close to the budget.

terraform {
  required_version = ">= 1.10"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

provider "aws" {
  region = var.region
  default_tags {
    tags = { project = "paymatch" }
  }
}

resource "aws_lightsail_key_pair" "admin" {
  name       = "paymatch-admin"
  public_key = var.admin_public_key
}

resource "aws_lightsail_instance" "server" {
  # Lightsail names are unique across servers, addresses, and disks.
  name              = "paymatch-server"
  availability_zone = "${var.region}a"
  blueprint_id      = "ubuntu_24_04"
  bundle_id         = var.bundle
  key_pair_name     = aws_lightsail_key_pair.admin.name
  user_data         = file("${path.module}/first-start.sh")

  # A daily copy of the whole disk, kept away from the server itself.
  add_on {
    type          = "AutoSnapshot"
    snapshot_time = "20:00"
    status        = "Enabled"
  }

  lifecycle {
    # Replacing the server would delete the database, so that has to be a deliberate choice.
    prevent_destroy = true
    ignore_changes  = [user_data]
  }
}

resource "aws_lightsail_static_ip" "server" {
  name = "paymatch"
}

resource "aws_lightsail_static_ip_attachment" "server" {
  static_ip_name = aws_lightsail_static_ip.server.name
  instance_name  = aws_lightsail_instance.server.name
}

resource "aws_lightsail_instance_public_ports" "server" {
  instance_name = aws_lightsail_instance.server.name

  # SSH is open because GitHub releases from changing addresses. It accepts keys only.
  dynamic "port_info" {
    for_each = { ssh = ["tcp", 22], http = ["tcp", 80], https = ["tcp", 443], http3 = ["udp", 443] }
    content {
      protocol  = port_info.value[0]
      from_port = port_info.value[1]
      to_port   = port_info.value[1]
    }
  }
}

resource "aws_budgets_budget" "monthly" {
  name         = "paymatch-monthly"
  budget_type  = "COST"
  limit_amount = var.monthly_budget_usd
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  dynamic "notification" {
    for_each = { half = [50, "ACTUAL"], most = [80, "ACTUAL"], forecast = [100, "FORECASTED"] }
    content {
      comparison_operator        = "GREATER_THAN"
      threshold                  = notification.value[0]
      threshold_type             = "PERCENTAGE"
      notification_type          = notification.value[1]
      subscriber_email_addresses = [var.alert_email]
    }
  }
}

output "address" {
  value = aws_lightsail_static_ip.server.ip_address
}
