terraform {
  required_version = ">= 1.6.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

# Reads AWS_ACCESS_KEY_ID & AWS_SECRET_ACCESS_KEY automatically from environment
provider "aws" {
  region = var.region_code
}

locals {
  short_id       = substr(lower(replace(var.cluster_id, "/[^a-zA-Z0-9]/", "")), 0, 8)
  safe_cluster   = lower(replace(var.cluster_name, "/[^a-zA-Z0-9-]/", "-"))
  cluster_prefix = "a8s-${local.short_id}"
}

module "aws_cluster" {
  source = "../../modules/aws-kubespray-workers"

  enabled                         = (var.control_plane_count + var.worker_count) > 0
  cluster_name                    = local.safe_cluster
  instance_name_prefix            = local.cluster_prefix
  control_plane_count             = var.control_plane_count
  control_plane_index_offset      = var.control_plane_index_offset
  control_plane_machine_types     = length(var.control_plane_instance_types) > 0 ? var.control_plane_instance_types : [var.control_plane_instance_type]
  control_plane_boot_disk_size_gb = var.disk_gb
  worker_count                    = var.worker_count
  index_offset                    = var.worker_index_offset
  aws_region                      = var.region_code
  zones                           = try(var.provider_config.zones, [])
  auto_discover_up_zones          = try(var.provider_config.auto_discover_up_zones, true)
  vpc_id                          = try(var.provider_config.vpc_id, null)
  worker_machine_types            = length(var.worker_instance_types) > 0 ? var.worker_instance_types : [var.worker_instance_type]
  root_volume_size_gb             = var.disk_gb
  ssh_user                        = var.ssh_user
  ssh_public_key                  = var.ssh_public_key
  ssh_source_ranges               = try(var.provider_config.ssh_source_ranges, ["0.0.0.0/0"])
  kubernetes_api_source_ranges    = try(var.provider_config.kubernetes_api_source_ranges, ["0.0.0.0/0"])
  wireguard_source_ranges         = var.enable_wireguard_firewall ? ["0.0.0.0/0"] : []
  allocate_elastic_ips            = try(var.provider_config.allocate_elastic_ips, true)
  public_ip_nodes                 = var.public_ip_nodes
  custom_firewall_rules = [
    {
      name          = "ingress-http-https"
      protocol      = "tcp"
      ports         = ["80", "443"]
      source_ranges = ["0.0.0.0/0"]
      target        = "all"
    }
  ]

  tags = {
    managed-by     = "a8s-provisioner"
    a8s-cluster-id = var.cluster_id
    cluster        = local.safe_cluster
  }
}
